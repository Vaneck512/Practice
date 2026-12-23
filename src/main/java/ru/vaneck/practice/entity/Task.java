package ru.vaneck.practice.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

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

    @Column(nullable = false)
    private String status;

    private String fileName;

    private String storedFileName;

    private LocalDate deadline;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    public Task() {}

    public Task(String title, String description, String status, String fileName, LocalDate deadline, User assignee) {
        this.title = title;
        this.description = description;
        this.status = status;
        this.fileName = fileName;
        this.deadline = deadline;
        this.assignee = assignee;
    }

    // Проверка: просрочена ли задача
    public boolean isOverdue() {
        if (deadline == null || "Завершена".equals(status)) return false;
        return deadline.isBefore(LocalDate.now());
    }

    // Проверка: горит ли дедлайн. Сегодня или в ближайшие 2 дня
    public boolean isUrgent() {
        if (deadline == null || "Завершена".equals(status) || isOverdue()) return false;
        long days = ChronoUnit.DAYS.between(LocalDate.now(), deadline);
        return days >= 0 && days <= 2;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getStoredFileName() { return storedFileName; }
    public void setStoredFileName(String storedFileName) { this.storedFileName = storedFileName; }
    public LocalDate getDeadline() { return deadline; }
    public void setDeadline(LocalDate deadline) { this.deadline = deadline; }
    public User getAssignee() { return assignee; }
    public void setAssignee(User assignee) { this.assignee = assignee; }
}
