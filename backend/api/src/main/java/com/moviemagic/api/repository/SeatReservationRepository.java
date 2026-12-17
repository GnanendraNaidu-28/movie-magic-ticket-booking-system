package com.moviemagic.api.repository;

import com.moviemagic.api.entity.SeatReservationEntity;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SeatReservationRepository extends JpaRepository<SeatReservationEntity, Long> {

  List<SeatReservationEntity> findByShowtimeKeyAndActiveSeatLockIsNotNull(String showtimeKey);

  List<SeatReservationEntity> findByShowtimeKeyAndSeatIdInAndActiveSeatLockIsNotNull(
      String showtimeKey, List<String> seatIds);

  List<SeatReservationEntity> findByBookingDraftId(String bookingDraftId);

  @Modifying
  @Query(
      "UPDATE SeatReservationEntity s SET s.status = 'EXPIRED', s.activeSeatLock = NULL "
          + "WHERE s.status = 'HELD' AND s.expiresAt < :now")
  int releaseExpiredHolds(@Param("now") Instant now);

  @Modifying
  @Query(
      "UPDATE SeatReservationEntity s SET s.status = 'RELEASED', s.activeSeatLock = NULL "
          + "WHERE s.bookingDraftId = :draftId AND s.status = 'HELD'")
  int releaseHoldByDraftId(@Param("draftId") String draftId);

  @Modifying
  @Query(
      "UPDATE SeatReservationEntity s SET s.status = 'BOOKED' "
          + "WHERE s.bookingDraftId = :draftId AND s.status = 'HELD' AND s.activeSeatLock IS NOT NULL")
  int markSeatsBookedByDraftId(@Param("draftId") String draftId);
}
