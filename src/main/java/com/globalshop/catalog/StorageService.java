package com.globalshop.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.globalshop.common.BusinessException;
import com.globalshop.config.ShopProperties;

/** Stores uploaded product images on local disk and serves them under /uploads/. Swap for S3/OSS in production. */
@Service
public class StorageService {

    private static final Logger log = LoggerFactory.getLogger(StorageService.class);
    private static final Set<String> ALLOWED = Set.of("jpg", "jpeg", "png", "webp", "gif");

    private final Path root;

    public StorageService(ShopProperties props) {
        this.root = Path.of(props.storage().dir()).toAbsolutePath().normalize();
    }

    public String storeImage(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException("文件为空");
        }
        String contentType = file.getContentType();
        String ext = StringUtils.getFilenameExtension(file.getOriginalFilename());
        ext = ext == null ? "" : ext.toLowerCase(Locale.ROOT);
        if (contentType == null || !contentType.startsWith("image/") || !ALLOWED.contains(ext)) {
            throw new BusinessException("只支持 jpg / png / webp / gif 图片");
        }
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        String relative = "%d/%02d/%s.%s".formatted(today.getYear(), today.getMonthValue(), UUID.randomUUID(), ext);
        Path target = root.resolve(relative).normalize();
        try (InputStream in = file.getInputStream()) {
            Files.createDirectories(target.getParent());
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store file", e);
        }
        String url = "/uploads/" + relative;
        // The image row is only written at commit; if the transaction rolls back, nothing points at the file.
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        deleteQuietly(url);
                    }
                }
            });
        }
        return url;
    }

    /**
     * Deletes a stored file once the current transaction has committed, so a rollback (or a failed
     * commit) never leaves an image row pointing at a missing file. Without a transaction it deletes now.
     */
    public void deleteAfterCommit(String url) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteQuietly(url);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteQuietly(url);
            }
        });
    }

    /** Best-effort delete for files we stored ourselves. External URLs are ignored. */
    void deleteQuietly(String url) {
        if (url == null || !url.startsWith("/uploads/")) {
            return;
        }
        Path target = root.resolve(url.substring("/uploads/".length())).normalize();
        if (!target.startsWith(root)) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            log.warn("Could not delete {}", target, e);
        }
    }
}
