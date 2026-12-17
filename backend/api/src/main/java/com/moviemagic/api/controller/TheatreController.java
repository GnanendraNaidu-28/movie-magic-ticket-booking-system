package com.moviemagic.api.controller;

import com.moviemagic.api.entity.ShowtimeEntity;
import com.moviemagic.api.entity.TheatreEntity;
import com.moviemagic.api.repository.ShowtimeRepository;
import com.moviemagic.api.repository.TheatreRepository;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class TheatreController {

  private final TheatreRepository theatreRepository;
  private final ShowtimeRepository showtimeRepository;

  public TheatreController(
      TheatreRepository theatreRepository, ShowtimeRepository showtimeRepository) {
    this.theatreRepository = theatreRepository;
    this.showtimeRepository = showtimeRepository;
  }

  @GetMapping("/theatres")
  public List<Map<String, Object>> listTheatres(@RequestParam(required = false) String city) {
    List<TheatreEntity> list =
        (city != null && !city.isBlank())
            ? theatreRepository.findByCityIgnoreCase(city.trim())
            : theatreRepository.findAll();

    return list.stream()
        .map(
            t -> {
              Map<String, Object> dto = new LinkedHashMap<>();
              dto.put("id", t.getId());
              dto.put("name", t.getName());
              dto.put("city", t.getCity());
              dto.put("area", t.getArea());
              dto.put("screenName", t.getScreenName());
              dto.put(
                  "showtimes",
                  Arrays.stream(t.getShowtimesCsv().split(",")).map(String::trim).toList());
              return dto;
            })
        .toList();
  }

  @GetMapping("/showtimes")
  public List<ShowtimeEntity> listShowtimes(
      @RequestParam(required = false) String movieId,
      @RequestParam(required = false) String theatreId) {
    if (movieId != null && !movieId.isBlank()) {
      return showtimeRepository.findByMovieId(movieId.trim());
    }
    if (theatreId != null && !theatreId.isBlank()) {
      return showtimeRepository.findByTheatreId(theatreId.trim());
    }
    return showtimeRepository.findAll();
  }
}
