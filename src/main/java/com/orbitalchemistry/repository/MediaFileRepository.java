package com.orbitalchemistry.repository;

import com.orbitalchemistry.model.MediaFile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MediaFileRepository extends JpaRepository<MediaFile, String> {}
