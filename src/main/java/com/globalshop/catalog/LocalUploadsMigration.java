package com.globalshop.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.globalshop.config.ShopProperties;

/**
 * One-off move from local disk to S3: start once with STORAGE_TYPE=s3 and STORAGE_MIGRATE_LOCAL_UPLOADS=true.
 * Every /uploads/... image referenced by products or order snapshots is uploaded under the same key and its
 * URL rewritten. Safe to run again (rewritten rows no longer match). Local files are kept as a backup.
 */
@Component
@ConditionalOnProperty(name = "shop.storage.type", havingValue = "s3")
public class LocalUploadsMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LocalUploadsMigration.class);
    private static final Map<String, String> CONTENT_TYPES = Map.of(
            "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png", "webp", "image/webp", "gif", "image/gif");

    public record Result(int uploaded, int missing, int rowsUpdated) {
    }

    private final JdbcTemplate jdbc;
    private final ImageStore store;
    private final Path localRoot;
    private final boolean enabled;

    public LocalUploadsMigration(JdbcTemplate jdbc, ImageStore store, ShopProperties props,
                                 @Value("${shop.storage.migrate-local-uploads:false}") boolean enabled) {
        this.jdbc = jdbc;
        this.store = store;
        this.localRoot = Path.of(props.storage().dir()).toAbsolutePath().normalize();
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (enabled) {
            Result r = migrate();
            log.info("Local uploads migrated to S3: {} files uploaded, {} missing locally, {} rows updated. "
                    + "Remove STORAGE_MIGRATE_LOCAL_UPLOADS; the files in {} can be deleted once the shop looks right.",
                    r.uploaded(), r.missing(), r.rowsUpdated(), localRoot);
        }
    }

    public Result migrate() {
        List<String> urls = jdbc.queryForList("""
                select url from product_images where url like '/uploads/%'
                union
                select image_url from order_items where image_url like '/uploads/%'""", String.class);
        int uploaded = 0;
        int missing = 0;
        int rows = 0;
        for (String url : urls) {
            String key = url.substring(LocalImageStore.URL_PREFIX.length());
            Path file = localRoot.resolve(key).normalize();
            if (!file.startsWith(localRoot) || !Files.isRegularFile(file)) {
                log.warn("Not migrated, file missing: {} ({})", url, file);
                missing++;
                continue;
            }
            String newUrl;
            try (InputStream in = Files.newInputStream(file)) {
                newUrl = store.put(key, in, Files.size(file), contentType(key));
            } catch (IOException | RuntimeException e) {
                throw new IllegalStateException("Uploading " + file + " failed; nothing after it was migrated", e);
            }
            uploaded++;
            rows += jdbc.update("update product_images set url = ? where url = ?", newUrl, url);
            rows += jdbc.update("update order_items set image_url = ? where image_url = ?", newUrl, url);
        }
        return new Result(uploaded, missing, rows);
    }

    private static String contentType(String key) {
        String ext = StringUtils.getFilenameExtension(key);
        return CONTENT_TYPES.getOrDefault(ext == null ? "" : ext.toLowerCase(Locale.ROOT), "application/octet-stream");
    }
}
