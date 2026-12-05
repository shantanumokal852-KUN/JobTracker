package com.jobtracker.repository;

import com.jobtracker.entity.Goal;
import com.jobtracker.entity.enums.GoalPeriodType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface GoalRepository extends JpaRepository<Goal, Long> {

    List<Goal> findByUserIdOrderByStartDateDesc(Long userId);

    Optional<Goal> findByIdAndUserId(Long id, Long userId);

    Optional<Goal> findByUserIdAndPeriodTypeAndStartDate(Long userId, GoalPeriodType periodType, LocalDate startDate);
}
