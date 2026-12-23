package ru.vaneck.practice.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "tasks")
public class Task {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    private LocalDate deadline;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "status_id", nullable = false)
    private TaskStatus status;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "author_id")
    private User author;

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<TaskAttachment> attachments = new ArrayList<>();

    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TaskHistory> history = new ArrayList<>();

    public Task() {}
    public Task(String title, String description, TaskStatus status, LocalDate deadline, User assignee, User author) {
        this.title = title;
        this.description = description;
        this.status = status;
        this.deadline = deadline;
        this.assignee = assignee;
        this.author = author;
    }

    public String getFileName() {
        return attachments.isEmpty() ? null : attachments.get(0).getOriginalName();
    }

    public boolean isOverdue() {
        if (deadline == null || (status != null && status.isCompleted())) return false;
        return deadline.isBefore(LocalDate.now());
    }

    public boolean isUrgent() {
        if (deadline == null || (status != null && status.isCompleted()) || isOverdue()) return false;
        long days = ChronoUnit.DAYS.between(LocalDate.now(), deadline);
        return days >= 0 && days <= 2;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public LocalDate getDeadline() { return deadline; }
    public void setDeadline(LocalDate deadline) { this.deadline = deadline; }
    public TaskStatus getStatus() { return status; }
    public void setStatus(TaskStatus status) { this.status = status; }
    public User getAssignee() { return assignee; }
    public void setAssignee(User assignee) { this.assignee = assignee; }
    public User getAuthor() { return author; }
    public void setAuthor(User author) { this.author = author; }
    public List<TaskAttachment> getAttachments() { return attachments; }
}
