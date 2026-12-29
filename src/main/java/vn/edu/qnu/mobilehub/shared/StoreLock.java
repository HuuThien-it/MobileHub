package vn.edu.qnu.mobilehub.shared;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class StoreLock {
    private final EntityManager em;
    public StoreLock(EntityManager em) { this.em = em; }
    @Bean
    ApplicationRunner initializeMutex(TransactionTemplate tx) {
        return args -> tx.executeWithoutResult(status -> {
            if (em.find(StoreMutex.class, 1L) == null) em.persist(new StoreMutex(1L));
        });
    }
    /** Gọi trước khi đọc/ghi dữ liệu nghiệp vụ trong transaction. */
    public void acquire() {
        if (em.find(StoreMutex.class, 1L, LockModeType.PESSIMISTIC_WRITE) == null)
            throw new IllegalStateException("Chưa khởi tạo khóa cửa hàng.");
    }
}
