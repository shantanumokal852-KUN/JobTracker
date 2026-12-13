package com.jobtracker.repository;

import com.jobtracker.entity.Interview;
import com.jobtracker.entity.enums.InterviewOutcome;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface InterviewRepository extends JpaRepository<Interview, Long> {

    @Query("SELECT i FROM Interview i JOIN FETCH i.application a WHERE i.id = :id AND a.user.id = :userId")
    Optional<Interview> findByIdAndUserId(@Param("id") Long id, @Param("userId") Long userId);

    @Query("SELECT i FROM Interview i JOIN FETCH i.application a WHERE a.id = :applicationId AND a.user.id = :userId ORDER BY i.interviewDate ASC")
    List<Interview> findByApplicationIdAndUserId(@Param("applicationId") Long applicationId, @Param("userId") Long userId);

    @Query("SELECT i FROM Interview i JOIN FETCH i.application a WHERE a.user.id = :userId ORDER BY i.interviewDate ASC")
    List<Interview> findAllByUserId(@Param("userId") Long userId);

    @Query("SELECT i FROM Interview i JOIN FETCH i.application a WHERE a.user.id = :userId AND i.interviewDate >= :now AND i.outcome = :outcome ORDER BY i.interviewDate ASC")
    List<Interview> findUpcomingByUserId(
            @Param("userId") Long userId,
            @Param("now") Instant now,
            @Param("outcome") InterviewOutcome outcome,
            Pageable pageable
    );

    default List<Interview> findUpcomingByUserId(Long userId, Instant now, InterviewOutcome outcome) {
        return findUpcomingByUserId(userId, now, outcome, Pageable.unpaged());
    }

    @Query("""
            SELECT i.interviewDate, i.outcome FROM Interview i
            WHERE i.application.user.id = :userId
              AND i.interviewDate >= :windowStart
            """)
    List<Object[]> findDateAndOutcomeSince(
            @Param("userId") Long userId,
            @Param("windowStart") Instant windowStart
    );

    @Query("SELECT i FROM Interview i JOIN FETCH i.application a WHERE a.user.id = :userId AND (i.interviewDate < :now OR i.outcome <> :pendingOutcome) ORDER BY i.interviewDate DESC")
    List<Interview> findCompletedOrPastByUserId(
            @Param("userId") Long userId,
            @Param("now") Instant now,
            @Param("pendingOutcome") InterviewOutcome pendingOutcome
    );

    @Query("SELECT COUNT(i) FROM Interview i WHERE i.application.user.id = :userId")
    long countByUserId(@Param("userId") Long userId);
}
