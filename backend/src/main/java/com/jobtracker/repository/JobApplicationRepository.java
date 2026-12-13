package com.jobtracker.repository;

import com.jobtracker.entity.JobApplication;
import com.jobtracker.entity.enums.ApplicationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {

    Optional<JobApplication> findByIdAndUserId(Long id, Long userId);

    @Query("""
            SELECT a FROM JobApplication a
            WHERE a.user.id = :userId
              AND (:status IS NULL OR a.status = :status)
            """)
    Page<JobApplication> findUserApplications(
            @Param("userId") Long userId,
            @Param("status") ApplicationStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT a FROM JobApplication a
            WHERE a.user.id = :userId
              AND (:status IS NULL OR a.status = :status)
              AND (LOWER(a.companyName) LIKE LOWER(CONCAT('%', :search, '%'))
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

    @Query("""
            SELECT a.applicationDate, COUNT(a) FROM JobApplication a
            WHERE a.user.id = :userId
              AND a.applicationDate BETWEEN :startDate AND :endDate
            GROUP BY a.applicationDate
            """)
    List<Object[]> countDailyByUserIdAndDateBetween(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
            SELECT a.status, COUNT(a) FROM JobApplication a
            WHERE a.user.id = :userId
              AND (:startDate IS NULL OR a.applicationDate >= :startDate)
              AND (:endDate IS NULL OR a.applicationDate <= :endDate)
            GROUP BY a.status
            """)
    List<Object[]> countByStatusForUserAndDateRange(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
            SELECT YEAR(a.applicationDate), MONTH(a.applicationDate), COUNT(a) FROM JobApplication a
            WHERE a.user.id = :userId
              AND (:startDate IS NULL OR a.applicationDate >= :startDate)
              AND (:endDate IS NULL OR a.applicationDate <= :endDate)
            GROUP BY YEAR(a.applicationDate), MONTH(a.applicationDate)
            """)
    List<Object[]> countMonthlyForUserAndDateRange(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
            SELECT COUNT(a) FROM JobApplication a
            WHERE a.user.id = :userId
              AND (:startDate IS NULL OR a.applicationDate >= :startDate)
              AND (:endDate IS NULL OR a.applicationDate <= :endDate)
              AND (a.status IN :interviewedStatuses OR EXISTS (
                  SELECT 1 FROM Interview i WHERE i.application = a
              ))
            """)
    long countInterviewedApplicationsForUserAndDateRange(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("interviewedStatuses") Collection<ApplicationStatus> interviewedStatuses
    );

    @Query("""
            SELECT a.companyName, COUNT(a) FROM JobApplication a
            WHERE a.user.id = :userId
              AND (:startDate IS NULL OR a.applicationDate >= :startDate)
              AND (:endDate IS NULL OR a.applicationDate <= :endDate)
            GROUP BY a.companyName
            ORDER BY COUNT(a) DESC, a.companyName ASC
            """)
    List<Object[]> countByCompanyForUserAndDateRange(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
            SELECT a.source, COUNT(a) FROM JobApplication a
            WHERE a.user.id = :userId
              AND (:startDate IS NULL OR a.applicationDate >= :startDate)
              AND (:endDate IS NULL OR a.applicationDate <= :endDate)
            GROUP BY a.source
            ORDER BY COUNT(a) DESC, a.source ASC
            """)
    List<Object[]> countBySourceForUserAndDateRange(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    List<JobApplication> findTop5ByUserIdOrderByApplicationDateDescCreatedAtDesc(Long userId);
}
