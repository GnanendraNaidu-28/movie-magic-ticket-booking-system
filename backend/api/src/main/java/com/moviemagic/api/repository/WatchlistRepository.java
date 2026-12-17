package com.moviemagic.api.repository;

import com.moviemagic.api.entity.WatchlistEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WatchlistRepository extends JpaRepository<WatchlistEntity, Long> {
  List<WatchlistEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
  Optional<WatchlistEntity> findByUserIdAndMovieId(Long userId, String movieId);
}
