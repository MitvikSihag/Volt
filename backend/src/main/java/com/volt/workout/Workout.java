package com.volt.workout;

import com.volt.common.BaseEntity;
import com.volt.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "workouts", indexes = {
        @Index(name = "idx_workouts_user_id", columnList = "user_id"),
        @Index(name = "idx_workouts_started_at", columnList = "started_at")
}, uniqueConstraints = @UniqueConstraint(name = "uq_workouts_user_client", columnNames = {"user_id", "client_id"}))
public class Workout extends BaseEntity {

    @NotNull
    @OnDelete(action = OnDeleteAction.CASCADE)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Size(max = 100)
    @Column(length = 100)
    private String title;

    @Size(max = 1000)
    @Column(length = 1000)
    private String notes;

    @Column(nullable = false)
    private Instant startedAt;

    @Column
    private Instant completedAt;

    @Min(1) @Max(10)
    @Column
    private Integer rpe;

    /** The app's session id, so a retried save returns this row instead of a copy. */
    @Size(max = 64)
    @Column(length = 64)
    private String clientId;

    @OneToMany(mappedBy = "workout", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<WorkoutExercise> exercises = new ArrayList<>();

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }

    public Integer getRpe() { return rpe; }
    public void setRpe(Integer rpe) { this.rpe = rpe; }

    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }

    public List<WorkoutExercise> getExercises() { return exercises; }

    public List<WorkoutSet> getAllSets() {
        return exercises.stream()
                .flatMap(e -> e.getSets().stream())
                .toList();
    }

    public boolean isInProgress() { return completedAt == null; }
}
