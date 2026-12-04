package cl.duoc.gaselvolcan.dispatch;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface DeliveryRepository extends JpaRepository<DeliveryEntity, Long> {
    Optional<DeliveryEntity> findByOrderId(Long orderId);
    List<DeliveryEntity> findByDriverEmailIgnoreCaseOrderByUpdatedAtDesc(String driverEmail);
    List<DeliveryEntity> findAllByOrderByUpdatedAtDesc();
}
