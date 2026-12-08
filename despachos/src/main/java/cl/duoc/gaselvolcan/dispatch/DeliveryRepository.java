package cl.duoc.gaselvolcan.dispatch;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
public interface DeliveryRepository extends JpaRepository<DeliveryEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from DeliveryEntity d where d.id = :id")
    Optional<DeliveryEntity> lockById(@Param("id") Long id);

    Optional<DeliveryEntity> findByOrderId(Long orderId);
    List<DeliveryEntity> findByDriverEmailIgnoreCaseOrderByUpdatedAtDesc(String driverEmail);
    List<DeliveryEntity> findAllByOrderByUpdatedAtDesc();
}
