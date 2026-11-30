package com.orbitalchemistry.service;

import com.orbitalchemistry.exception.BadRequestException;
import com.orbitalchemistry.model.MediaFile;
import com.orbitalchemistry.repository.MediaFileRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

/** Saves admin-uploaded images in the database. The type comes from the file's bytes and the name is random, never from the upload. */
@Service
public class StorageService {

    private final MediaFileRepository files;
    public StorageService(MediaFileRepository files) { this.files = files; }

    public String saveImage(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BadRequestException("Choose an image first");
        if (file.getSize() > 3L * 1024 * 1024) throw new BadRequestException("Image must be under 3 MB");
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Could not read the image");
        }
        String ext = detect(bytes);
        if (ext == null) throw new BadRequestException("Only JPG, PNG or WebP images are allowed");

        MediaFile m = new MediaFile();
        m.name = UUID.randomUUID() + "." + ext;
        m.contentType = ext.equals("png") ? "image/png" : ext.equals("webp") ? "image/webp" : "image/jpeg";
        m.data = bytes;
        files.save(m);
        return "/uploads/" + m.name;
    }

    private static String detect(byte[] b) {
        if (b.length >= 4 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "png";
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "jpg";
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "webp";
        return null;
    }
}
