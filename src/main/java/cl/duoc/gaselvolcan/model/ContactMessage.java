package cl.duoc.gaselvolcan.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "mensaje_contacto")
public class ContactMessage {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(nullable = false, length = 100)
    public String name;

    @Column(nullable = false, length = 100)
    public String email;

    @Column(nullable = false, length = 500)
    public String comment;

    @Column(nullable = false)
    public Instant createdAt = Instant.now();

    @Column(nullable = false, length = 20)
    public String status = "NUEVO";

    protected ContactMessage() {}

    public ContactMessage(String name, String email, String comment) {
        this.name = name; this.email = email; this.comment = comment;
    }
}
