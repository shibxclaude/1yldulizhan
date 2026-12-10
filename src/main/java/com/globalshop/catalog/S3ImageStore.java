package com.globalshop.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.globalshop.config.ShopProperties;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;

/**
 * Product images in an S3-compatible bucket. Objects get long-lived cache headers: keys contain a random
 * UUID and are never overwritten, so a CDN can cache them forever.
 */
@Component
@ConditionalOnProperty(name = "shop.storage.type", havingValue = "s3")
public class S3ImageStore implements ImageStore, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(S3ImageStore.class);
    static final String CACHE_CONTROL = "public, max-age=31536000, immutable";

    private final S3Client s3;
    private final S3Settings settings;

    public S3ImageStore(S3Settings settings, ShopProperties props) {
        if (S3Settings.blank(settings.bucket())) {
            throw new IllegalStateException("STORAGE_TYPE=s3 needs S3_BUCKET");
        }
        if (S3Settings.blank(settings.publicUrl())) {
            throw new IllegalStateException("STORAGE_TYPE=s3 needs S3_PUBLIC_URL (CDN or public bucket URL)");
        }
        // Images on an https storefront must be https too, or browsers block them as mixed content.
        if (props.baseUrl().startsWith("https://") && !settings.publicUrl().startsWith("https://")) {
            throw new IllegalStateException("S3_PUBLIC_URL must be https when SHOP_BASE_URL is https: " + settings.publicUrl());
        }
        this.settings = settings;
        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(settings.region()))
                .forcePathStyle(settings.pathStyle());
        if (!S3Settings.blank(settings.endpoint())) {
            builder.endpointOverride(URI.create(settings.endpoint()));
        }
        builder.credentialsProvider(S3Settings.blank(settings.accessKey())
                ? DefaultCredentialsProvider.builder().build()
                : StaticCredentialsProvider.create(AwsBasicCredentials.create(settings.accessKey(), settings.secretKey())));
        this.s3 = builder.build();
    }

    @Override
    public String put(String key, InputStream content, long size, String contentType) throws IOException {
        String objectKey = settings.keyPrefix() + key;
        s3.putObject(r -> r.bucket(settings.bucket()).key(objectKey).contentType(contentType).cacheControl(CACHE_CONTROL),
                RequestBody.fromInputStream(content, size));
        return settings.publicUrl() + "/" + objectKey;
    }

    @Override
    public boolean owns(String url) {
        return url != null && url.startsWith(settings.publicUrl() + "/" + settings.keyPrefix());
    }

    @Override
    public void deleteQuietly(String url) {
        if (!owns(url)) {
            return;
        }
        String objectKey = url.substring(settings.publicUrl().length() + 1);
        try {
            s3.deleteObject(r -> r.bucket(settings.bucket()).key(objectKey));
        } catch (RuntimeException e) {
            log.warn("Could not delete s3://{}/{}", settings.bucket(), objectKey, e);
        }
    }

    S3Client client() {
        return s3;
    }

    String bucket() {
        return settings.bucket();
    }

    @Override
    public void destroy() {
        s3.close();
    }
}
