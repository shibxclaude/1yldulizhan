package com.globalshop.catalog;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import com.globalshop.common.BusinessException;

/**
 * Validates uploaded product images and keeps the files in step with the database: a file is deleted only
 * after the transaction that removed its row commits, and an upload is removed again if its transaction
 * rolls back. Where files live is the active {@link ImageStore} (local disk or S3).
 */
@Service
public class StorageService {

    private static final Set<String> ALLOWED = Set.of("jpg", "jpeg", "png", "webp", "gif");

    private final ImageStore store;

    public StorageService(ImageStore store) {
        this.store = store;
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
        String key = "%d/%02d/%s.%s".formatted(today.getYear(), today.getMonthValue(), UUID.randomUUID(), ext);
        String url;
        try (InputStream in = file.getInputStream()) {
            url = store.put(key, in, file.getSize(), contentType);
        } catch (IOException | RuntimeException e) {
            throw new BusinessException("图片保存失败，请稍后重试");
        }
        // The image row is only written at commit; if the transaction rolls back, nothing points at the file.
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status != STATUS_COMMITTED) {
                        store.deleteQuietly(url);
                    }
                }
            });
        }
        return url;
    }

    /**
     * Deletes a stored file once the current transaction has committed, so a rollback (or a failed
     * commit) never leaves an image row pointing at a missing file. Without a transaction it deletes now.
     * External image URLs are left alone.
     */
    public void deleteAfterCommit(String url) {
        if (!store.owns(url)) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            store.deleteQuietly(url);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                store.deleteQuietly(url);
            }
        });
    }
}
