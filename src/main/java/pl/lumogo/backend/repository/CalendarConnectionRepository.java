package pl.lumogo.backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pl.lumogo.backend.model.CalendarConnection;

import java.util.Optional;

public interface CalendarConnectionRepository extends JpaRepository<CalendarConnection, Long> {
    Optional<CalendarConnection> findByUserEmail(String userEmail);
    void deleteByUserEmail(String userEmail);
}
