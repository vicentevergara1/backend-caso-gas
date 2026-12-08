package cl.duoc.gaselvolcan.dto.contact;

import cl.duoc.gaselvolcan.model.ContactMessage;

import java.time.Instant;

public record AdminContactView(
        Long id,
        String name,
        String email,
        String comment,
        Instant createdAt,
        String status) {

    public static AdminContactView from(ContactMessage message) {
        return new AdminContactView(
            message.id,
            message.name,
            message.email,
            message.comment,
            message.createdAt,
            message.status);
    }
}
