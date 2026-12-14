package pl.lumogo.backend.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import pl.lumogo.backend.dto.WidgetStatusResponse;
import pl.lumogo.backend.repository.ActivityLogRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class WidgetService {

    private static final List<String> MOTIVATION_MESSAGES = List.of(
        "Dzisiaj dasz radę! Zrób kolejny krok do celu.",
        "Mały postęp to nadal postęp. Jesteś bliżej swojego celu niż wczoraj.",
        "Wykonaj dziś zadanie, a jutro będzie łatwiej.",
        "Pamiętaj: regularność buduje zwyczaje. Kontynuuj!"
    );

    private static final List<String> NOTIFICATIONS = List.of(
        "Sprawdź swój plan treningowy na dziś.",
        "Uzupełnij profil, by otrzymywać lepsze propozycje.",
        "Masz nowe pomysły na aktywność — zobacz je teraz.",
        "Zrób przegląd swoich zainteresowań i ustaw cel na dziś."
    );

    private static final List<String> SUGGESTIONS = List.of(
        "Wybierz nowy cel na dziś",
        "Sprawdź rekomendowane zainteresowania",
        "Zacznij sesję treningową",
        "Dodaj notatkę do swojego planu"
    );

    private final ActivityLogRepository activities;
    private final Clock clock;

    @Autowired
    public WidgetService(ActivityLogRepository activities) {
        this(activities, Clock.systemDefaultZone());
    }

    WidgetService(ActivityLogRepository activities, Clock clock) {
        this.activities = activities;
        this.clock = clock;
    }

    public WidgetStatusResponse getWidgetStatus(String email) {
        LocalDateTime now = LocalDateTime.now(clock);
        String nextReminder = now.plusHours(3).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        int variation = Math.abs((email == null ? 0 : email.hashCode())) % MOTIVATION_MESSAGES.size();
        LocalDate today = LocalDate.now(clock);
        int streakDays = calculateStreakDays(activities.findDistinctActivityDates(email, today), today);

        return new WidgetStatusResponse(
            "success",
            MOTIVATION_MESSAGES.get((now.getDayOfYear() + variation) % MOTIVATION_MESSAGES.size()),
            NOTIFICATIONS.get((now.getHour() + variation) % NOTIFICATIONS.size()),
            nextReminder,
            streakDays,
            SUGGESTIONS,
            true,
            email == null ? null : email.trim().toLowerCase()
        );
    }

    static int calculateStreakDays(List<LocalDate> activityDates, LocalDate today) {
        Set<LocalDate> dates = new HashSet<>(activityDates);
        LocalDate currentDay = dates.contains(today) ? today : today.minusDays(1);
        if (!dates.contains(currentDay)) {
            return 0;
        }

        int streak = 0;
        while (dates.contains(currentDay)) {
            streak++;
            currentDay = currentDay.minusDays(1);
        }
        return streak;
    }
}
