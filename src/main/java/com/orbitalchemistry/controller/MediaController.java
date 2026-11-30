package com.orbitalchemistry.controller;

import com.orbitalchemistry.exception.ResourceNotFoundException;
import com.orbitalchemistry.model.MediaFile;
import com.orbitalchemistry.repository.MediaFileRepository;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/** Serves uploaded images at /uploads/<name>. Names are random, so browsers can cache them for a long time. */
@RestController
public class MediaController {

    private final MediaFileRepository files;
    public MediaController(MediaFileRepository files) { this.files = files; }

    @GetMapping("/uploads/{name:[A-Za-z0-9-]+\\.[a-z]+}")
    public ResponseEntity<byte[]> get(@PathVariable String name) {
        MediaFile m = files.findById(name).orElseThrow(() -> new ResourceNotFoundException("Image not found"));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(m.contentType))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic().immutable())
                .body(m.data);
    }
}
