package ru.vaneck.practice.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "task_attachments")
public class TaskAttachment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @Column(nullable = false)
    private String originalName;

    @Column(nullable = false)
    private String storedName;

    private LocalDateTime uploadedAt = LocalDateTime.now();

    public TaskAttachment() {}
    public TaskAttachment(Task task, String originalName, String storedName) {
        this.task = task;
        this.originalName = originalName;
        this.storedName = storedName;
    }

    public Long getId() { return id; }
    public Task getTask() { return task; }
    public void setTask(Task task) { this.task = task; }
    public String getOriginalName() { return originalName; }
    public String getStoredName() { return storedName; }
}
