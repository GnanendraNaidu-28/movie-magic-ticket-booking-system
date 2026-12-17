package com.moviemagic.api.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moviemagic.api.dto.MovieDtos.MovieRequest;
import com.moviemagic.api.entity.PlatformSettingsEntity;
import com.moviemagic.api.entity.Role;
import com.moviemagic.api.entity.ShowtimeEntity;
import com.moviemagic.api.entity.TheatreEntity;
import com.moviemagic.api.entity.UserEntity;
import com.moviemagic.api.repository.PlatformSettingsRepository;
import com.moviemagic.api.repository.ShowtimeRepository;
import com.moviemagic.api.repository.TheatreRepository;
import com.moviemagic.api.repository.UserRepository;
import com.moviemagic.api.service.MovieService;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class CatalogSeeder implements CommandLineRunner {

  private static final Logger log = LoggerFactory.getLogger(CatalogSeeder.class);

  private final MovieService movieService;
  private final TheatreRepository theatreRepository;
  private final ShowtimeRepository showtimeRepository;
  private final UserRepository userRepository;
  private final PlatformSettingsRepository settingsRepository;
  private final PasswordEncoder passwordEncoder;
  private final ObjectMapper objectMapper;

  @Value("${app.admin-bootstrap.username:admin}")
  private String adminBootstrapUsername;

  @Value("${app.admin-bootstrap.email:admin@moviemagic.local}")
  private String adminBootstrapEmail;

  @Value("${app.admin-bootstrap.password:}")
  private String adminBootstrapPassword;

  @Value("${app.admin-bootstrap.require-password-change:true}")
  private boolean requirePasswordChange;

  public CatalogSeeder(
      MovieService movieService,
      TheatreRepository theatreRepository,
      ShowtimeRepository showtimeRepository,
      UserRepository userRepository,
      PlatformSettingsRepository settingsRepository,
      PasswordEncoder passwordEncoder,
      ObjectMapper objectMapper) {
    this.movieService = movieService;
    this.theatreRepository = theatreRepository;
    this.showtimeRepository = showtimeRepository;
    this.userRepository = userRepository;
    this.settingsRepository = settingsRepository;
    this.passwordEncoder = passwordEncoder;
    this.objectMapper = objectMapper;
  }

  @Override
  public void run(String... args) {
    seedDefaultSettings();
    seedMoviesIdempotently();
    seedTheatresIdempotently();
    seedSampleShowtimesIdempotently();
    seedInitialAdminAccount();
  }

  private void seedDefaultSettings() {
    if (!settingsRepository.existsById(1L)) {
      settingsRepository.save(new PlatformSettingsEntity());
    }
  }

  private void seedMoviesIdempotently() {
    try (InputStream is = new ClassPathResource("seed/movies-2026-12.json").getInputStream()) {
      List<MovieRequest> catalog = objectMapper.readValue(is, new TypeReference<>() {});
      Map<String, Object> summary = movieService.importMerge(catalog);
      log.info(
          "Movie catalog sync complete: added={}, total={}",
          summary.get("addedCount"),
          summary.get("totalCount"));
    } catch (Exception ex) {
      log.warn("Could not load seed/movies-2026-12.json: {}", ex.getMessage());
    }
  }

  private void seedTheatresIdempotently() {
    List<TheatreEntity> theatres =
        List.of(
            theatre("tht-hyd-01", "PVR Icon: Banjara Hills", "Hyderabad", "Road No. 12, Banjara Hills", "Audi 01 • Laser IMAX", "10:30 AM,01:45 PM,05:15 PM,08:45 PM"),
            theatre("tht-hyd-02", "AMB Cinemas: Gachibowli", "Hyderabad", "Kondapur Main Road", "Screen 03 • Dolby Atmos", "11:15 AM,02:30 PM,06:00 PM,09:30 PM"),
            theatre("tht-hyd-03", "INOX: Prism Mall", "Hyderabad", "Financial District", "Audi 02 • 4K Projection", "12:00 PM,03:20 PM,06:50 PM,10:15 PM"),
            theatre("tht-blr-01", "PVR: Orion Mall", "Bengaluru", "Rajajinagar", "Audi 01 • IMAX", "10:15 AM,01:30 PM,05:00 PM,08:30 PM"),
            theatre("tht-blr-02", "INOX: Garuda Mall", "Bengaluru", "Magrath Road", "Screen 04 • Dolby Atmos", "11:45 AM,03:00 PM,06:30 PM,09:45 PM"),
            theatre("tht-mum-01", "PVR Icon: Phoenix Palladium", "Mumbai", "Lower Parel", "Audi 02 • Laser 4K", "10:45 AM,02:00 PM,05:30 PM,09:00 PM"),
            theatre("tht-mum-02", "INOX: Megaplex Inorbit", "Mumbai", "Malad West", "Screen 01 • IMAX", "11:30 AM,02:45 PM,06:15 PM,09:30 PM"),
            theatre("tht-del-01", "PVR Director’s Cut: Ambience", "Delhi NCR", "Vasant Kunj", "Audi 01 • Luxe", "11:00 AM,02:15 PM,05:45 PM,09:15 PM"),
            theatre("tht-del-02", "INOX: Nehru Place", "Delhi NCR", "South Delhi", "Screen 02 • Dolby Atmos", "10:30 AM,01:50 PM,05:10 PM,08:40 PM"),
            theatre("tht-chn-01", "SPI Palazzo: Nexus Vijaya", "Chennai", "Vadapalani", "Audi 01 • IMAX", "10:20 AM,01:40 PM,05:05 PM,08:35 PM"),
            theatre("tht-chn-02", "PVR: VR Chennai", "Chennai", "Anna Nagar", "Screen 03 • Dolby Atmos", "11:30 AM,02:55 PM,06:20 PM,09:40 PM"));

    for (TheatreEntity t : theatres) {
      if (!theatreRepository.existsById(t.getId())) {
        theatreRepository.save(t);
      }
    }
  }

  private void seedSampleShowtimesIdempotently() {
    String today = LocalDate.now().toString();
    List<String> movieIds = List.of("mov-101", "mov-102", "mov-106", "mov-110");
    for (String movieId : movieIds) {
      for (TheatreEntity t : theatreRepository.findAll()) {
        for (String slot : t.getShowtimesCsv().split(",")) {
          String trimmedSlot = slot.trim();
          String key = movieId + "__" + t.getId() + "__" + today + "__" + trimmedSlot.replace(" ", "");
          if (showtimeRepository.findByShowtimeKey(key).isEmpty()) {
            ShowtimeEntity st = new ShowtimeEntity();
            st.setShowtimeKey(key);
            st.setMovieId(movieId);
            st.setTheatreId(t.getId());
            st.setShowDate(today);
            st.setShowTime(trimmedSlot);
            st.setRegularPrice(180);
            st.setPremiumPrice(260);
            st.setReclinerPrice(420);
            showtimeRepository.save(st);
          }
        }
      }
    }
  }

  private void seedInitialAdminAccount() {
    if (adminBootstrapPassword == null || adminBootstrapPassword.isBlank()) {
      return;
    }
    String username = adminBootstrapUsername.trim().toLowerCase();
    String email = adminBootstrapEmail.trim().toLowerCase();
    if (!userRepository.existsByUsernameIgnoreCase(username)
        && !userRepository.existsByEmailIgnoreCase(email)) {
      UserEntity admin = new UserEntity();
      admin.setUsername(username);
      admin.setFullName("MOVIE MAGIC Administrator");
      admin.setEmail(email);
      admin.setPasswordHash(passwordEncoder.encode(adminBootstrapPassword));
      admin.setRole(Role.ROLE_ADMIN);
      admin.setMustChangePassword(requirePasswordChange);
      userRepository.save(admin);
      log.info("Initialized BCrypt-hashed admin account username={} mustChangePassword={}", username, requirePasswordChange);
    }
  }

  private TheatreEntity theatre(
      String id, String name, String city, String area, String screenName, String showtimesCsv) {
    TheatreEntity t = new TheatreEntity();
    t.setId(id);
    t.setName(name);
    t.setCity(city);
    t.setArea(area);
    t.setScreenName(screenName);
    t.setShowtimesCsv(showtimesCsv);
    return t;
  }
}
