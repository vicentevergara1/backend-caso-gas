package cl.duoc.gaselvolcan.dto.contact;

import cl.duoc.gaselvolcan.model.ContactMessage;

import java.time.Instant;

public record ContactView(Long id, Instant createdAt, String status) {
    public static ContactView from(ContactMessage message) {
        return new ContactView(message.id, message.createdAt, message.status);
    }
}
