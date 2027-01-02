package vn.edu.qnu.mobilehub.sales.snapshot;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

/** Insert only, mandatory outer sale transaction; duplicate lineId fails instead of overwriting. */
@Component
public class OrderLineSnapshotWriter {
    private final EntityManager em;
    public OrderLineSnapshotWriter(EntityManager em) { this.em=em; }

    @Transactional(propagation=Propagation.MANDATORY)
    public void insertAll(List<OrderLineSnapshot> snapshots) {
        snapshots.forEach(em::persist);
        em.flush();
    }
}
