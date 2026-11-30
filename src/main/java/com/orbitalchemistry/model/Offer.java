package com.orbitalchemistry.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/** Popup offer shown to visitors. courseId is a plain id (no relation), so deleting a course never breaks it. */
@Entity
@Table(name = "offers")
public class Offer {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) public Long id;
    @Column(nullable = false, length = 200) public String title;
    @Column(columnDefinition = "TEXT") public String message;
    @Column(length = 40) public String buttonText;
    public Long courseId;                 // optional: where the button goes
    @Column(length = 30) public String couponCode;   // optional: shown in the popup
    /** Uploaded image as a small data URL (the admin page resizes it), or an https link. */
    @Column(columnDefinition = "LONGTEXT") public String thumbnail;
    public boolean active = true;
    public LocalDate startsAt;            // optional schedule (Indian time)
    public LocalDate endsAt;
    @Column(nullable = false) public Instant updatedAt = Instant.now();
}
