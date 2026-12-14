package pl.lumogo.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pl.lumogo.backend.model.AppUser;
import pl.lumogo.backend.model.SavedPlan;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SavedPlanRepository extends JpaRepository<SavedPlan, Long> {

    List<SavedPlan> findByUserOrderByPlannedDateAscStartTimeAsc(AppUser user);

    Optional<SavedPlan> findByIdAndUser(Long id, AppUser user);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from SavedPlan p where p.id = :id and p.user = :user")
    Optional<SavedPlan> findByIdAndUserForUpdate(@Param("id") Long id, @Param("user") AppUser user);

    long countByUser(AppUser user);

    @Query("select distinct p.plannedDate from SavedPlan p "
        + "where p.user.email = :email and p.plannedDate <= :date")
    List<LocalDate> findDistinctActivityDates(@Param("email") String email, @Param("date") LocalDate date);

    void deleteByUser(AppUser user);
}