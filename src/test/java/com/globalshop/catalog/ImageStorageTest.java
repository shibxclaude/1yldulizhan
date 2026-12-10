package com.globalshop.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.globalshop.config.ShopProperties;

class ImageStorageTest {

    @TempDir Path dir;

    @AfterEach
    void clearSynchronization() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void onlyHttpsImageUrlsAreAccepted() {
        assertThat(ProductAdminService.isHttpsUrl("https://cdn.example.com/a.jpg")).isTrue();
        assertThat(ProductAdminService.isHttpsUrl("HTTPS://cdn.example.com/a.jpg")).isTrue();
        assertThat(ProductAdminService.isHttpsUrl("http://cdn.example.com/a.jpg")).isFalse();
        assertThat(ProductAdminService.isHttpsUrl("https:///a.jpg")).isFalse();
        assertThat(ProductAdminService.isHttpsUrl("https://user:pw@cdn.example.com/a.jpg")).isFalse();
        assertThat(ProductAdminService.isHttpsUrl("javascript:alert(1)")).isFalse();
        assertThat(ProductAdminService.isHttpsUrl("https://cdn.example.com/a b.jpg")).isFalse();
    }

    @Test
    void deletedImageFileSurvivesRollbackAndGoesAfterCommit() throws Exception {
        StorageService storage = storage();
        String url = storage.storeImage(png());
        Path file = dir.resolve(url.substring("/uploads/".length()));

        TransactionSynchronizationManager.initSynchronization();
        storage.deleteAfterCommit(url);
        complete(TransactionSynchronization.STATUS_ROLLED_BACK, false);
        assertThat(file).exists();

        TransactionSynchronizationManager.initSynchronization();
        storage.deleteAfterCommit(url);
        complete(TransactionSynchronization.STATUS_COMMITTED, true);
        assertThat(file).doesNotExist();
    }

    @Test
    void uploadedFileIsRemovedWhenTheTransactionRollsBack() throws Exception {
        StorageService storage = storage();
        TransactionSynchronizationManager.initSynchronization();
        String url = storage.storeImage(png());
        Path file = dir.resolve(url.substring("/uploads/".length()));
        assertThat(file).exists();
        complete(TransactionSynchronization.STATUS_ROLLED_BACK, false);
        assertThat(file).doesNotExist();
        assertThat(Files.list(file.getParent())).isEmpty();
    }

    private StorageService storage() {
        return new StorageService(new LocalImageStore(new ShopProperties("Shop", "http://localhost", "USD", null, null, null,
                new ShopProperties.Storage("local", dir.toString()), new ShopProperties.Payment("mock", null), null)));
    }

    private static MockMultipartFile png() {
        return new MockMultipartFile("file", "a.png", "image/png", new byte[] {1, 2, 3});
    }

    /** Runs the registered callbacks the way a transaction manager would, then clears them. */
    private static void complete(int status, boolean committed) {
        var syncs = TransactionSynchronizationManager.getSynchronizations();
        TransactionSynchronizationManager.clearSynchronization();
        if (committed) {
            syncs.forEach(TransactionSynchronization::afterCommit);
        }
        syncs.forEach(s -> s.afterCompletion(status));
    }
}
