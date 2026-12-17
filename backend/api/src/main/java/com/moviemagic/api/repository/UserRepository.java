package com.moviemagic.api.repository;

import com.moviemagic.api.entity.UserEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserEntity, Long> {
  Optional<UserEntity> findByEmailIgnoreCase(String email);
  Optional<UserEntity> findByUsernameIgnoreCase(String username);
  Optional<UserEntity> findByEmailIgnoreCaseOrUsernameIgnoreCase(String email, String username);
  boolean existsByEmailIgnoreCase(String email);
  boolean existsByUsernameIgnoreCase(String username);
}
