package cl.duoc.gaselvolcan.repository;

import cl.duoc.gaselvolcan.model.UserAccount;

import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    Optional<UserAccount> findByRun(String run);
    boolean existsByRun(String run);
    long countByRoleAndEnabledTrue(UserAccount.Role role);
    List<UserAccount> findByRoleAndEnabledTrueOrderByNameAsc(UserAccount.Role role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UserAccount u where u.role = :role and u.enabled = true order by u.id")
    List<UserAccount> lockActiveUsersByRole(UserAccount.Role role);
}
