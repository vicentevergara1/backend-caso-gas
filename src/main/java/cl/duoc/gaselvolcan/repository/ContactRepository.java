package cl.duoc.gaselvolcan.repository;

import cl.duoc.gaselvolcan.model.ContactMessage;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactRepository extends JpaRepository<ContactMessage, Long> {}
