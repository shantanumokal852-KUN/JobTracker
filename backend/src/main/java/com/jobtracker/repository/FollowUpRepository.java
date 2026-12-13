package com.jobtracker.repository;

import com.jobtracker.entity.FollowUp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FollowUpRepository extends JpaRepository<FollowUp, Long> {

    @Query("SELECT f FROM FollowUp f JOIN FETCH f.application a WHERE f.user.id = :userId ORDER BY f.completed ASC, f.followUpDate ASC")
    List<FollowUp> findAllByUserId(@Param("userId") Long userId);

    @Query("SELECT f FROM FollowUp f JOIN FETCH f.application a WHERE f.id = :id AND f.user.id = :userId")
    Optional<FollowUp> findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    @Query("SELECT f FROM FollowUp f JOIN FETCH f.application a WHERE f.user.id = :userId AND f.completed = false AND f.followUpDate < :today ORDER BY f.followUpDate ASC")
    List<FollowUp> findOverdueByUserId(@Param("userId") Long userId, @Param("today") LocalDate today);

    @Query("SELECT f FROM FollowUp f JOIN FETCH f.application a WHERE f.user.id = :userId AND f.completed = false AND f.followUpDate >= :today ORDER BY f.followUpDate ASC")
    List<FollowUp> findUpcomingByUserId(@Param("userId") Long userId, @Param("today") LocalDate today);

    @Query("SELECT f FROM FollowUp f JOIN FETCH f.application a WHERE f.user.id = :userId AND f.completed = true ORDER BY f.followUpDate DESC")
    List<FollowUp> findCompletedByUserId(@Param("userId") Long userId);

    @Query("SELECT f FROM FollowUp f JOIN FETCH f.application a WHERE f.application.id = :applicationId AND f.user.id = :userId ORDER BY f.followUpDate ASC")
    List<FollowUp> findByApplicationIdAndUserId(@Param("applicationId") Long applicationId, @Param("userId") Long userId);
}
