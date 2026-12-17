package com.moviemagic.api.repository;

import com.moviemagic.api.entity.SnackOrderEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SnackOrderRepository extends JpaRepository<SnackOrderEntity, Long> {

  Optional<SnackOrderEntity> findByBookingDraftId(String bookingDraftId);
}
