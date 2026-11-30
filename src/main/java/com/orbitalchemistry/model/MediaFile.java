package com.orbitalchemistry.model;

import jakarta.persistence.*;
import java.time.Instant;

/** An uploaded image stored in the database, so it survives restarts on hosts with temporary disks. */
@Entity
@Table(name = "media_files")
public class MediaFile {
    @Id @Column(length = 80) public String name;                      // random-uuid.ext
    @Column(nullable = false, length = 40) public String contentType;
    @Lob @Column(nullable = false, columnDefinition = "LONGBLOB") public byte[] data;
    @Column(nullable = false, updatable = false) public Instant createdAt = Instant.now();
}
