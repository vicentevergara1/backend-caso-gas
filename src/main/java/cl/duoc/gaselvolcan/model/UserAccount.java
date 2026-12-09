package cl.duoc.gaselvolcan.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "usuario")
public class UserAccount {
    public enum Role { ROLE_ADMIN, ROLE_VENDEDOR, ROLE_CLIENTE, ROLE_OPERADORA, ROLE_REPARTIDOR }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;

    @Column(nullable = true, unique = true, length = 9) public String run;

    /** Nombre completo derivado de firstName + lastName; se conserva por compatibilidad. */
    @Column(nullable = false, length = 120) public String name;

    @Column(nullable = false, length = 50) public String firstName;

    @Column(nullable = false, length = 100) public String lastName;

    @Column(nullable = false, unique = true, length = 180) public String email;

    @Column(nullable = false) public String passwordHash;

    @Column(name = "birth_date") public LocalDate birthDate;

    @Column(length = 100) public String region;

    @Column(length = 100) public String commune;

    @Column(length = 300) public String address;

    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 25) public Role role;

    @Column(nullable = false) public boolean enabled = true;

    protected UserAccount() {}

    public UserAccount(String run, String firstName, String lastName, String email,
                       String passwordHash, LocalDate birthDate, String region,
                       String commune, String address, Role role) {
        this.run = run;
        this.firstName = firstName;
        this.lastName = lastName == null ? "" : lastName;
        this.name = (firstName + " " + this.lastName).trim();
        if (this.name.length() > 120) this.name = this.name.substring(0, 120);
        this.email = email;
        this.passwordHash = passwordHash;
        this.birthDate = birthDate;
        this.region = region;
        this.commune = commune;
        this.address = address;
        this.role = role;
    }

    public void refreshName() {
        this.lastName = lastName == null ? "" : lastName;
        String fullName = (firstName + " " + this.lastName).trim();
        this.name = fullName.length() > 120 ? fullName.substring(0, 120) : fullName;
    }
}
