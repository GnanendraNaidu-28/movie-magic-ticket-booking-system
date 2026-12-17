package com.moviemagic.api.repository;

import com.moviemagic.api.entity.MovieEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MovieRepository extends JpaRepository<MovieEntity, String> {
  boolean existsByTitleIgnoreCaseAndLanguageIgnoreCase(String title, String language);
  List<MovieEntity> findAllByOrderByCreatedAtDesc();
}
