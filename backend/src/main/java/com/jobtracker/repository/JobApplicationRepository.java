package com.jobtracker.repository;

import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.enums.ApplicationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {

    Optional<JobApplication> findByIdAndUserId(Long id, Long userId);

    @Query("""
            SELECT a FROM JobApplication a
            WHERE a.user.id = :userId
              AND (:status IS NULL OR a.status = :status)
              AND (:search IS NULL OR LOWER(a.companyName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(a.jobTitle) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<JobApplication> searchUserApplications(
            @Param("userId") Long userId,
            @Param("status") ApplicationStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    long countByUserId(Long userId);

    long countByUserIdAndStatus(Long userId, ApplicationStatus status);

    long countByUserIdAndApplicationDateBetween(Long userId, LocalDate startDate, LocalDate endDate);

    List<JobApplication> findTop5ByUserIdOrderByApplicationDateDescCreatedAtDesc(Long userId);

    List<JobApplication> findByUserId(Long userId);

    List<JobApplication> findByUserIdAndApplicationDateBetween(Long userId, LocalDate startDate, LocalDate endDate);
}
