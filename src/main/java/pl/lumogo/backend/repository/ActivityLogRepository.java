package pl.lumogo.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pl.lumogo.backend.model.ActivityLog;
import pl.lumogo.backend.model.AppUser;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {

    List<ActivityLog> findByUserOrderByActivityDateDescCreatedAtDesc(AppUser user);

    List<ActivityLog> findByUserAndSourcePlanIdIsNotNull(AppUser user);

    Optional<ActivityLog> findByUserAndSourcePlanId(AppUser user, Long sourcePlanId);

    @Query("select distinct a.activityDate from ActivityLog a "
        + "where a.user.email = :email and a.activityDate <= :date")
    List<LocalDate> findDistinctActivityDates(@Param("email") String email, @Param("date") LocalDate date);

    void deleteByUser(AppUser user);
}
