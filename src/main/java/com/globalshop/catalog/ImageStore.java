package com.globalshop.catalog;

import java.io.IOException;
import java.io.InputStream;

/** Where uploaded product images live. One implementation is active, chosen by shop.storage.type. */
public interface ImageStore {

    /**
     * Stores an image under {@code key} (e.g. {@code 2026/12/<uuid>.jpg}) and returns the URL saved in the
     * database and used in pages: {@code /uploads/...} for local disk, an absolute CDN URL for S3.
     */
    String put(String key, InputStream content, long size, String contentType) throws IOException;

    /** Whether {@code url} points at a file this store manages (external image URLs do not). */
    boolean owns(String url);

    /** Deletes a file this store manages; failures are logged, not thrown. */
    void deleteQuietly(String url);
}
