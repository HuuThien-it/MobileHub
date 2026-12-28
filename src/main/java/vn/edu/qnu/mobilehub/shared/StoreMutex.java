package vn.edu.qnu.mobilehub.shared;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** Một điểm bán; hàng khóa duy nhất để tuần tự hóa các giao dịch ghi. */
@Entity
public class StoreMutex {
    @Id private Long id;
    protected StoreMutex() {}
    public StoreMutex(long id) { this.id = id; }
}
