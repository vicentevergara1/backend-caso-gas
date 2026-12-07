package cl.duoc.gaselvolcan.repository;

import cl.duoc.gaselvolcan.model.UserAccount;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    Optional<UserAccount> findByRun(String run);
    boolean existsByRun(String run);
    long countByRole(UserAccount.Role role);
}
