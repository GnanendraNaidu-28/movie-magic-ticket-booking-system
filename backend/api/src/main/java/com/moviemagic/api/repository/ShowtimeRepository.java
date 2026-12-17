package com.moviemagic.api.repository;

import com.moviemagic.api.entity.ShowtimeEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShowtimeRepository extends JpaRepository<ShowtimeEntity, Long> {
  Optional<ShowtimeEntity> findByShowtimeKey(String showtimeKey);
  List<ShowtimeEntity> findByMovieId(String movieId);
  List<ShowtimeEntity> findByTheatreId(String theatreId);
}
