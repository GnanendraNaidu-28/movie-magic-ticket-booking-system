-- Screen Squad MySQL 8.4 Relational Schema (Reference DDL)
-- Database: screen_squad_db

CREATE DATABASE IF NOT EXISTS screen_squad_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE screen_squad_db;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  full_name VARCHAR(120) NOT NULL,
  email VARCHAR(160) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(30) NOT NULL DEFAULT 'ROLE_USER',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS movies (
  id VARCHAR(40) PRIMARY KEY,
  title VARCHAR(180) NOT NULL,
  language VARCHAR(60) NOT NULL,
  duration VARCHAR(40) NOT NULL DEFAULT 'TBA',
  release_date VARCHAR(20) NOT NULL,
  rating VARCHAR(30) NOT NULL DEFAULT 'Not Rated',
  format VARCHAR(60) NOT NULL DEFAULT '2D',
  director VARCHAR(160) NOT NULL DEFAULT '',
  poster TEXT NOT NULL,
  fallback_poster VARCHAR(255) DEFAULT 'images/posters/crimson-horizon.svg',
  trailer_url VARCHAR(500) DEFAULT '',
  description TEXT NOT NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'now_showing',
  is_featured BOOLEAN NOT NULL DEFAULT FALSE,
  is_popular BOOLEAN NOT NULL DEFAULT FALSE,
  is_recently_released BOOLEAN NOT NULL DEFAULT FALSE,
  popularity_rank INT NULL,
  booking_trend VARCHAR(80) DEFAULT 'Now Running',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS movie_genres (
  movie_id VARCHAR(40) NOT NULL,
  genre_order INT NOT NULL,
  genre VARCHAR(60) NOT NULL,
  PRIMARY KEY (movie_id, genre_order),
  CONSTRAINT fk_movie_genres_movie FOREIGN KEY (movie_id) REFERENCES movies(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS movie_cast (
  movie_id VARCHAR(40) NOT NULL,
  cast_order INT NOT NULL,
  cast_member VARCHAR(120) NOT NULL,
  PRIMARY KEY (movie_id, cast_order),
  CONSTRAINT fk_movie_cast_movie FOREIGN KEY (movie_id) REFERENCES movies(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS theatres (
  id VARCHAR(40) PRIMARY KEY,
  name VARCHAR(160) NOT NULL,
  city VARCHAR(80) NOT NULL,
  area VARCHAR(160) NOT NULL,
  screen_name VARCHAR(120) NOT NULL,
  showtimes_csv VARCHAR(255) NOT NULL
);

CREATE TABLE IF NOT EXISTS showtimes (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  showtime_key VARCHAR(160) NOT NULL UNIQUE,
  movie_id VARCHAR(40) NOT NULL,
  theatre_id VARCHAR(40) NOT NULL,
  show_date VARCHAR(20) NOT NULL,
  show_time VARCHAR(30) NOT NULL,
  regular_price INT NOT NULL DEFAULT 180,
  premium_price INT NOT NULL DEFAULT 260,
  recliner_price INT NOT NULL DEFAULT 420
);

CREATE TABLE IF NOT EXISTS bookings (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  booking_draft_id VARCHAR(60) NOT NULL UNIQUE,
  idempotency_key VARCHAR(100) NOT NULL UNIQUE,
  user_id BIGINT NULL,
  showtime_key VARCHAR(160) NOT NULL,
  movie_id VARCHAR(40) NOT NULL,
  theatre_id VARCHAR(40) NOT NULL,
  show_date VARCHAR(20) NOT NULL,
  show_time VARCHAR(30) NOT NULL,
  seat_ids_csv VARCHAR(255) NOT NULL,
  ticket_amount INT NOT NULL DEFAULT 0,
  snacks_amount INT NOT NULL DEFAULT 0,
  convenience_fee INT NOT NULL DEFAULT 0,
  tax_amount INT NOT NULL DEFAULT 0,
  total_amount INT NOT NULL,
  status VARCHAR(30) NOT NULL DEFAULT 'PENDING_PAYMENT',
  hold_expires_at TIMESTAMP NOT NULL,
  razorpay_order_id VARCHAR(80) NULL,
  razorpay_payment_id VARCHAR(80) NULL,
  confirmed_at TIMESTAMP NULL,
  failure_reason VARCHAR(255) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS payments (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  payment_reference VARCHAR(60) NOT NULL UNIQUE,
  booking_draft_id VARCHAR(60) NOT NULL,
  razorpay_order_id VARCHAR(80) NOT NULL UNIQUE,
  razorpay_payment_id VARCHAR(80) NULL UNIQUE,
  razorpay_signature VARCHAR(255) NULL,
  amount_paise INT NOT NULL,
  currency VARCHAR(10) NOT NULL DEFAULT 'INR',
  status VARCHAR(30) NOT NULL DEFAULT 'CREATED',
  idempotency_key VARCHAR(100) NOT NULL UNIQUE,
  verified_via VARCHAR(40) NULL,
  failure_reason VARCHAR(255) NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS seat_reservations (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  showtime_key VARCHAR(160) NOT NULL,
  seat_id VARCHAR(10) NOT NULL,
  active_seat_lock VARCHAR(10) NULL,
  category VARCHAR(30) NOT NULL,
  price INT NOT NULL,
  booking_draft_id VARCHAR(60) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'HELD',
  expires_at TIMESTAMP NOT NULL,
  CONSTRAINT uk_showtime_active_seat UNIQUE (showtime_key, active_seat_lock)
);

CREATE TABLE IF NOT EXISTS snack_categories (
  id VARCHAR(40) PRIMARY KEY,
  name VARCHAR(80) NOT NULL,
  tagline VARCHAR(160) NULL,
  display_order INT NOT NULL
);

CREATE TABLE IF NOT EXISTS snacks (
  id VARCHAR(40) PRIMARY KEY,
  category_id VARCHAR(40) NOT NULL,
  name VARCHAR(120) NOT NULL,
  description VARCHAR(300) NOT NULL,
  price INT NOT NULL,
  image_url VARCHAR(255) NOT NULL,
  fallback_image_url VARCHAR(255) NOT NULL DEFAULT 'images/snacks/fallback-snack.svg',
  is_veg BOOLEAN NOT NULL DEFAULT TRUE,
  is_available BOOLEAN NOT NULL DEFAULT TRUE,
  is_popular BOOLEAN NOT NULL DEFAULT FALSE,
  badge VARCHAR(60) NULL,
  serving_info VARCHAR(80) NULL,
  display_order INT NOT NULL,
  CONSTRAINT fk_snacks_category FOREIGN KEY (category_id) REFERENCES snack_categories(id)
);

CREATE TABLE IF NOT EXISTS snack_orders (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  booking_draft_id VARCHAR(60) NOT NULL UNIQUE,
  status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
  total_items INT NOT NULL DEFAULT 0,
  snacks_subtotal INT NOT NULL DEFAULT 0,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS snack_order_items (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  snack_order_id BIGINT NOT NULL,
  snack_id VARCHAR(40) NOT NULL,
  snack_name VARCHAR(120) NOT NULL,
  category_id VARCHAR(40) NOT NULL,
  unit_price INT NOT NULL,
  quantity INT NOT NULL,
  line_total INT NOT NULL,
  CONSTRAINT fk_snack_order_items_order FOREIGN KEY (snack_order_id) REFERENCES snack_orders(id) ON DELETE CASCADE
);
