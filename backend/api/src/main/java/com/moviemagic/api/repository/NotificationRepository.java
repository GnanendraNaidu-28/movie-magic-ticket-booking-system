package com.moviemagic.api.repository;

import com.moviemagic.api.entity.NotificationEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<NotificationEntity, String> {
  List<NotificationEntity> findTop100ByOrderByCreatedAtDesc();
}
