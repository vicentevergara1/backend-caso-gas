package cl.duoc.gaselvolcan.repository;

import cl.duoc.gaselvolcan.model.RefreshSession;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface RefreshSessionRepository extends JpaRepository<RefreshSession, Long> {
    Optional<RefreshSession> findByTokenHash(String tokenHash);
    List<RefreshSession> findByUserIdOrderByExpiresAtAsc(Long userId);
    long countByUserId(Long userId);
    void deleteByUserId(Long userId);
    void deleteByExpiresAtBefore(Instant instant);
}
