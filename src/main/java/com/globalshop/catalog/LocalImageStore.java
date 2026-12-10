package com.globalshop.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.globalshop.config.ShopProperties;

/** Files under shop.storage.dir, served by WebConfig at /uploads/. Fine for one server; use S3 beyond that. */
@Component
@ConditionalOnProperty(name = "shop.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalImageStore implements ImageStore {

    static final String URL_PREFIX = "/uploads/";
    private static final Logger log = LoggerFactory.getLogger(LocalImageStore.class);

    private final Path root;

    public LocalImageStore(ShopProperties props) {
        this.root = Path.of(props.storage().dir()).toAbsolutePath().normalize();
    }

    @Override
    public String put(String key, InputStream content, long size, String contentType) throws IOException {
        Path target = resolve(key);
        Files.createDirectories(target.getParent());
        Files.copy(content, target, StandardCopyOption.REPLACE_EXISTING);
        return URL_PREFIX + key;
    }

    @Override
    public boolean owns(String url) {
        return url != null && url.startsWith(URL_PREFIX);
    }

    @Override
    public void deleteQuietly(String url) {
        if (!owns(url)) {
            return;
        }
        try {
            Files.deleteIfExists(resolve(url.substring(URL_PREFIX.length())));
        } catch (IOException | IllegalArgumentException e) {
            log.warn("Could not delete {}", url, e);
        }
    }

    private Path resolve(String key) {
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Path outside the storage directory: " + key);
        }
        return target;
    }
}
