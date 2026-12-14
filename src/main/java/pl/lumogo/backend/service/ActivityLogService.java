package pl.lumogo.backend.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.lumogo.backend.dto.ActivityLogDto;
import pl.lumogo.backend.model.ActivityLog;
import pl.lumogo.backend.model.AppUser;
import pl.lumogo.backend.model.SavedPlan;
import pl.lumogo.backend.repository.ActivityLogRepository;
import pl.lumogo.backend.repository.AppUserRepository;
import pl.lumogo.backend.repository.SavedPlanRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class ActivityLogService {

    private final ActivityLogRepository activities;
    private final AppUserRepository users;
    private final SavedPlanRepository plans;
    private final Clock clock;

    @Autowired
    public ActivityLogService(ActivityLogRepository activities, AppUserRepository users, SavedPlanRepository plans) {
        this(activities, users, plans, Clock.systemDefaultZone());
    }

    ActivityLogService(ActivityLogRepository activities, AppUserRepository users, SavedPlanRepository plans, Clock clock) {
        this.activities = activities;
        this.users = users;
        this.plans = plans;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ActivityLogDto> list(String email) {
        return activities.findByUserOrderByActivityDateDescCreatedAtDesc(user(email)).stream()
            .map(ActivityLogDto::from)
            .toList();
    }

    @Transactional
    public ActivityLogDto create(String email, ActivityLogDto.Create request) {
        AppUser user = user(email);
        if (request == null) {
            throw new IllegalArgumentException("Dane aktywności są wymagane");
        }
        validateActivity(request.activityEmoji(), request.activityLabel(), request.activityDate());
        ActivityLog activity = new ActivityLog(user, request.activityEmoji().trim(), request.activityLabel().trim(),
            request.activityDate(), null);
        return ActivityLogDto.from(activities.save(activity));
    }

    @Transactional
    public ActivityLogDto completePlan(String email, Long planId, ActivityLogDto.CompletePlan request) {
        AppUser user = user(email);
        SavedPlan plan = plans.findByIdAndUserForUpdate(planId, user).orElseThrow(UserNotFoundException::new);

        ActivityLog existing = activities.findByUserAndSourcePlanId(user, planId).orElse(null);
        if (existing != null) {
            return ActivityLogDto.from(existing);
        }

        LocalDate completedDate = request == null || request.activityDate() == null
            ? (plan.getPlannedDate() == null ? LocalDate.now(clock) : plan.getPlannedDate())
            : request.activityDate();
        validateActivity(plan.getActivityEmoji(), plan.getActivityLabel(), completedDate);

        ActivityLog activity = new ActivityLog(user, plan.getActivityEmoji(), plan.getActivityLabel(),
            completedDate, planId);
        return ActivityLogDto.from(activities.save(activity));
    }

    private AppUser user(String email) {
        return users.findByEmail(email).orElseThrow(UserNotFoundException::new);
    }

    private void validateActivity(String emoji, String label, LocalDate date) {
        require(emoji, "activityEmoji", 16);
        require(label, "activityLabel", 80);
        if (date == null) {
            throw new IllegalArgumentException("Data aktywności jest wymagana");
        }
        if (date.isAfter(LocalDate.now(clock))) {
            throw new IllegalArgumentException("Nie można zapisać aktywności z przyszłości");
        }
    }

    private static void require(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Pole " + field + " jest wymagane");
        }
        if (value.length() > maxLength) {
            throw new IllegalArgumentException("Pole " + field + " może mieć najwyżej " + maxLength + " znaków");
        }
    }
}
