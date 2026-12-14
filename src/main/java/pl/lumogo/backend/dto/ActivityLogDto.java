package pl.lumogo.backend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import pl.lumogo.backend.model.ActivityLog;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Schema(description = "Wykonana aktywność zalogowana przez użytkownika")
public record ActivityLogDto(
    Long id,
    Long userId,
    String activityEmoji,
    String activityLabel,
    LocalDate activityDate,
    Long sourcePlanId,
    LocalDateTime createdAt
) {
    public static ActivityLogDto from(ActivityLog activity) {
        return new ActivityLogDto(activity.getId(), activity.getUser().getId(), activity.getActivityEmoji(),
            activity.getActivityLabel(), activity.getActivityDate(), activity.getSourcePlanId(), activity.getCreatedAt());
    }

    @Schema(description = "Nowa wykonana aktywność. Data może być wsteczna, ale nie może być z przyszłości.")
    public record Create(
        @Schema(example = "🏃") String activityEmoji,
        @Schema(example = "Running") String activityLabel,
        @Schema(example = "2026-12-09") LocalDate activityDate
    ) {
    }

    @Schema(description = "Potwierdzenie wykonania zapisanego planu; activityDate opcjonalnie pozwala wskazać datę wykonania.")
    public record CompletePlan(
        @Schema(example = "2026-12-09") LocalDate activityDate
    ) {
    }
}
