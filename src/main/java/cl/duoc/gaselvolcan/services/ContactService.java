package cl.duoc.gaselvolcan.services;

import cl.duoc.gaselvolcan.dto.contact.ContactRequest;
import cl.duoc.gaselvolcan.dto.contact.ContactView;
import cl.duoc.gaselvolcan.model.ContactMessage;
import cl.duoc.gaselvolcan.repository.ContactRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContactService {
    private final ContactRepository messages;

    public ContactService(ContactRepository messages) { this.messages = messages; }

    @Transactional
    public ContactView create(ContactRequest request) {
        ContactMessage message = messages.saveAndFlush(new ContactMessage(
            request.name().trim(), request.email().trim().toLowerCase(), request.comment().trim()));
        return ContactView.from(message);
    }
}
