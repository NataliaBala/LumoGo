package pl.lumogo.backend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "activity_log",
    indexes = @Index(name = "idx_activity_log_user_date", columnList = "user_id,activity_date"),
    uniqueConstraints = @UniqueConstraint(name = "uk_activity_log_source_plan", columnNames = "source_plan_id"))
public class ActivityLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Column(nullable = false, length = 16)
    private String activityEmoji;

    @Column(nullable = false, length = 80)
    private String activityLabel;

    @Column(name = "activity_date", nullable = false)
    private LocalDate activityDate;

    @Column(name = "source_plan_id")
    private Long sourcePlanId;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected ActivityLog() {
    }

    public ActivityLog(AppUser user, String activityEmoji, String activityLabel,
                       LocalDate activityDate, Long sourcePlanId) {
        this.user = user;
        this.activityEmoji = activityEmoji;
        this.activityLabel = activityLabel;
        this.activityDate = activityDate;
        this.sourcePlanId = sourcePlanId;
    }

    public Long getId() {
        return id;
    }

    public AppUser getUser() {
        return user;
    }

    public String getActivityEmoji() {
        return activityEmoji;
    }

    public String getActivityLabel() {
        return activityLabel;
    }

    public LocalDate getActivityDate() {
        return activityDate;
    }

    public Long getSourcePlanId() {
        return sourcePlanId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
