package com.orbitalchemistry.service;

import com.orbitalchemistry.dto.FeatureDtos.*;
import com.orbitalchemistry.exception.ResourceNotFoundException;
import com.orbitalchemistry.model.ContactMessage;
import com.orbitalchemistry.repository.ContactMessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ContactService {

    private final ContactMessageRepository repo;
    public ContactService(ContactMessageRepository repo) { this.repo = repo; }

    public void submit(ContactRequest r) {
        ContactMessage m = new ContactMessage();
        m.name = r.name().trim();
        m.email = r.email().trim().toLowerCase();
        m.message = r.message().trim();
        repo.save(m);
    }

    @Transactional(readOnly = true)
    public List<ContactView> list() {
        return repo.findAllByOrderByIdDesc().stream().map(this::view).toList();
    }

    public ContactView toggleHandled(Long id) {
        ContactMessage m = find(id);
        m.handled = !m.handled;
        return view(m);
    }

    public void delete(Long id) { repo.delete(find(id)); }

    private ContactMessage find(Long id) { return repo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Message not found")); }
    private ContactView view(ContactMessage m) { return new ContactView(m.id, m.name, m.email, m.message, m.createdAt, m.handled); }
}
