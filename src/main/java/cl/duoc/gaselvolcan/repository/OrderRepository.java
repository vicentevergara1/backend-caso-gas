package cl.duoc.gaselvolcan.repository;

import cl.duoc.gaselvolcan.model.OrderEntity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<OrderEntity, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from OrderEntity o where o.id = :id")
    Optional<OrderEntity> lockById(@Param("id") Long id);

    List<OrderEntity> findAllByOrderByCreatedAtDesc();
    Optional<OrderEntity> findByIdAndUserId(Long id, Long userId);
    List<OrderEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
}
