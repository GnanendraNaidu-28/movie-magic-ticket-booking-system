package com.moviemagic.api.repository;

import com.moviemagic.api.entity.TheatreEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TheatreRepository extends JpaRepository<TheatreEntity, String> {
  List<TheatreEntity> findByCityIgnoreCase(String city);
}
