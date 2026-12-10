package com.globalshop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

import com.globalshop.cart.Cart;
import com.globalshop.catalog.LocalUploadsMigration;
import com.globalshop.catalog.ProductAdminService;
import com.globalshop.catalog.StorageService;
import com.globalshop.order.CheckoutForm;
import com.globalshop.order.OrderService;
import com.globalshop.order.ShopOrder;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

/**
 * STORAGE_TYPE=s3 against a real S3-compatible server (RustFS): uploads, deletes after commit, cleanup on rollback, the CSP for an http
 * bucket, and the one-off migration of local uploads. Adds images to "canvas-tote-bag" and removes them again.
 */
class S3StorageTest extends PostgresIntegrationTest {

    private static final String BUCKET = "shop-images";
    private static final String USER = "shop-test";
    private static final String PASSWORD = "shop-test-secret";

    /** RustFS: an S3-compatible server that checks credentials like the real thing (MinIO's image is gone). */
    @SuppressWarnings("resource")
    static final GenericContainer<?> RUSTFS = new GenericContainer<>("rustfs/rustfs:latest")
            .withEnv("RUSTFS_ACCESS_KEY", USER)
            .withEnv("RUSTFS_SECRET_KEY", PASSWORD)
            .withExposedPorts(9000)
            .waitingFor(Wait.forHttp("/health").forPort(9000));
    static final Path LOCAL_UPLOADS;
    static final S3Client S3;

    static {
        RUSTFS.start();
        S3 = S3Client.builder()
                .endpointOverride(URI.create(endpoint()))
                .region(Region.US_EAST_1)
                .forcePathStyle(true)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(USER, PASSWORD)))
                .build();
        S3.createBucket(r -> r.bucket(BUCKET));
        // Anonymous read, as a public bucket behind a CDN would be configured.
        S3.putBucketPolicy(r -> r.bucket(BUCKET).policy("""
                {"Version":"2012-10-17","Statement":[{"Effect":"Allow","Principal":{"AWS":["*"]},
                 "Action":["s3:GetObject"],"Resource":["arn:aws:s3:::%s/*"]}]}""".formatted(BUCKET)));
        try {
            LOCAL_UPLOADS = Files.createTempDirectory("legacy-uploads");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String endpoint() {
        return "http://" + RUSTFS.getHost() + ":" + RUSTFS.getMappedPort(9000);
    }

    static String publicUrl() {
        return endpoint() + "/" + BUCKET;
    }

    @DynamicPropertySource
    static void s3(DynamicPropertyRegistry registry) {
        registry.add("shop.storage.type", () -> "s3");
        registry.add("shop.storage.dir", LOCAL_UPLOADS::toString);
        registry.add("shop.storage.s3.bucket", () -> BUCKET);
        registry.add("shop.storage.s3.endpoint", S3StorageTest::endpoint);
        registry.add("shop.storage.s3.access-key", () -> USER);
        registry.add("shop.storage.s3.secret-key", () -> PASSWORD);
        registry.add("shop.storage.s3.public-url", S3StorageTest::publicUrl);
        registry.add("shop.storage.s3.path-style", () -> "true");
    }

    @Autowired ProductAdminService products;
    @Autowired StorageService storage;
    @Autowired LocalUploadsMigration migration;
    @Autowired OrderService orderService;
    @Autowired TransactionTemplate tx;
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;

    @Test
    void uploadedImageGoesToTheBucketAndIsDeletedAfterCommit() throws Exception {
        long productId = productId();
        products.addImages(productId, List.of(new MockMultipartFile("files", "tote.png", "image/png", new byte[] {1, 2, 3, 4})));

        var image = jdbc.queryForMap("select id, url from product_images where product_id = ? order by id desc limit 1", productId);
        String url = (String) image.get("url");
        assertThat(url).startsWith(publicUrl() + "/uploads/").endsWith(".png");
        String key = key(url);
        var head = S3.headObject(r -> r.bucket(BUCKET).key(key));
        assertThat(head.contentType()).isEqualTo("image/png");
        assertThat(head.cacheControl()).isEqualTo("public, max-age=31536000, immutable");
        assertThat(head.contentLength()).isEqualTo(4);
        // What a browser does with the URL stored in the database: plain anonymous GET.
        var response = java.net.http.HttpClient.newHttpClient().send(
                java.net.http.HttpRequest.newBuilder(URI.create(url)).build(),
                java.net.http.HttpResponse.BodyHandlers.ofByteArray());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).containsExactly(1, 2, 3, 4);

        products.deleteImage(productId, (Long) image.get("id"));
        assertThatThrownBy(() -> S3.headObject(r -> r.bucket(BUCKET).key(key))).isInstanceOf(NoSuchKeyException.class);
    }

    @Test
    void uploadIsRemovedFromTheBucketWhenTheTransactionRollsBack() {
        String url = tx.execute(status -> {
            String stored = storage.storeImage(new MockMultipartFile("files", "a.jpg", "image/jpeg", new byte[] {9}));
            assertThat(S3.headObject(r -> r.bucket(BUCKET).key(key(stored))).contentLength()).isEqualTo(1);
            status.setRollbackOnly();
            return stored;
        });
        assertThatThrownBy(() -> S3.headObject(r -> r.bucket(BUCKET).key(key(url)))).isInstanceOf(NoSuchKeyException.class);
    }

    @Test
    void externalImageUrlsAreNeverDeletedFromTheBucket() {
        long productId = productId();
        products.addImageUrl(productId, "https://cdn.example.com/elsewhere.jpg");
        Long id = jdbc.queryForObject("select id from product_images where product_id = ? and url = ?", Long.class,
                productId, "https://cdn.example.com/elsewhere.jpg");
        products.deleteImage(productId, id);   // must not try to touch the bucket
        assertThat(jdbc.queryForObject("select count(*) from product_images where id = ?", Integer.class, id)).isZero();
    }

    @Test
    void httpBucketOriginIsAllowedByTheContentSecurityPolicy() throws Exception {
        String csp = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/"))
                .andReturn().getResponse().getHeader("Content-Security-Policy");
        assertThat(csp).contains("img-src 'self' https: data: " + endpoint() + ";");
    }

    @Test
    void localUploadsAreMigratedOnceAndUrlsRewritten() throws Exception {
        long productId = productId();
        String legacyUrl = "/uploads/2025/01/legacy-" + System.nanoTime() + ".png";
        Path file = LOCAL_UPLOADS.resolve(legacyUrl.substring("/uploads/".length()));
        Files.createDirectories(file.getParent());
        Files.write(file, new byte[] {7, 7, 7});
        String missingUrl = "/uploads/2025/01/gone-" + System.nanoTime() + ".png";
        jdbc.update("insert into product_images (product_id, url, alt, sort_order) values (?, ?, 'legacy', 90), (?, ?, 'gone', 91)",
                productId, legacyUrl, productId, missingUrl);
        ShopOrder order = placeOrder();
        jdbc.update("update order_items set image_url = ? where order_id = ?", legacyUrl, order.getId());

        LocalUploadsMigration.Result first = migration.migrate();

        String migrated = publicUrl() + "/uploads/" + legacyUrl.substring("/uploads/".length());
        assertThat(first.uploaded()).isEqualTo(1);
        assertThat(first.missing()).isGreaterThanOrEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from product_images where url = ?", Integer.class, migrated)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select image_url from order_items where order_id = ?", String.class, order.getId()))
                .isEqualTo(migrated);
        assertThat(S3.headObject(r -> r.bucket(BUCKET).key(key(migrated))).contentType()).isEqualTo("image/png");
        assertThat(jdbc.queryForObject("select count(*) from product_images where url = ?", Integer.class, missingUrl))
                .as("missing files keep their old URL").isEqualTo(1);
        assertThat(file).as("local copy kept as a backup").exists();

        assertThat(migration.migrate().uploaded()).as("second run has nothing left to upload").isZero();

        jdbc.update("delete from product_images where url in (?, ?)", migrated, missingUrl);
    }

    private long productId() {
        return jdbc.queryForObject("select id from products where slug = 'canvas-tote-bag'", Long.class);
    }

    private static String key(String url) {
        return url.substring(publicUrl().length() + 1);
    }

    private ShopOrder placeOrder() {
        jdbc.update("update product_variants set stock = 100 where sku = 'TOTE-NAT'");
        Cart cart = new Cart();
        cart.add(jdbc.queryForObject("select id from product_variants where sku = 'TOTE-NAT'", Long.class), 1);
        CheckoutForm f = new CheckoutForm();
        f.setEmail("s3-" + System.nanoTime() + "@example.com");
        f.setFullName("Bucket Test");
        f.setLine1("1 Main St");
        f.setCity("Austin");
        f.setPostalCode("78701");
        f.setCountry("US");
        return orderService.placeOrder(cart, f, null);
    }
}
