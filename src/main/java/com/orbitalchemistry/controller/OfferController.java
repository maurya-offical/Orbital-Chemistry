package com.orbitalchemistry.controller;

import com.orbitalchemistry.dto.OfferDtos.*;
import com.orbitalchemistry.service.OfferService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
public class OfferController {

    private final OfferService service;
    public OfferController(OfferService service) { this.service = service; }

    /** Public: empty list when no offer is live. */
    @GetMapping("/api/offers/active")
    public List<OfferView> active() { return service.active(); }

    @GetMapping("/api/admin/offers")
    public List<OfferView> list() { return service.listAll(); }

    @PostMapping("/api/admin/offers") @ResponseStatus(HttpStatus.CREATED)
    public OfferView create(@Valid @RequestBody OfferRequest r) { return service.create(r); }

    @PutMapping("/api/admin/offers/{id}")
    public OfferView update(@PathVariable Long id, @Valid @RequestBody OfferRequest r) { return service.update(id, r); }

    @DeleteMapping("/api/admin/offers/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.delete(id); }
}
