package com.globalshop.catalog;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * shop.storage.s3.*: an S3-compatible bucket for product images (AWS S3, Cloudflare R2, MinIO).
 *
 * @param bucket     bucket name
 * @param region     AWS region; "auto" for R2
 * @param endpoint   empty for AWS; e.g. https://&lt;account&gt;.r2.cloudflarestorage.com or http://localhost:9000
 * @param accessKey  empty = the SDK's default credentials chain (IAM role, AWS_* env, ~/.aws)
 * @param secretKey  secret for accessKey
 * @param publicUrl  where browsers fetch the objects: CDN or public bucket URL, without trailing slash
 * @param keyPrefix  prefix for object keys, e.g. "uploads/"
 * @param pathStyle  path-style addressing (MinIO needs it)
 */
@ConfigurationProperties(prefix = "shop.storage.s3")
public record S3Settings(String bucket, String region, String endpoint, String accessKey, String secretKey,
                         String publicUrl, String keyPrefix, boolean pathStyle) {

    public S3Settings {
        region = blank(region) ? "us-east-1" : region;
        keyPrefix = keyPrefix == null ? "uploads/" : keyPrefix;
        if (!keyPrefix.isEmpty() && !keyPrefix.endsWith("/")) {
            keyPrefix = keyPrefix + "/";
        }
        if (publicUrl != null && publicUrl.endsWith("/")) {
            publicUrl = publicUrl.substring(0, publicUrl.length() - 1);
        }
    }

    static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
