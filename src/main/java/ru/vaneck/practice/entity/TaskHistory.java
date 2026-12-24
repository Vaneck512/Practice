package ru.vaneck.practice.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "task_history")
public class TaskHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    private String oldStatus;
    private String newStatus;
    private LocalDateTime changedAt = LocalDateTime.now();

    public TaskHistory() {}
    public TaskHistory(Task task, String oldStatus, String newStatus) {
        this.task = task;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
    }

    public Long getId() { return id; }
    public String getOldStatus() { return oldStatus; }
    public String getNewStatus() { return newStatus; }
    public LocalDateTime getChangedAt() { return changedAt; }
}
