package ru.vaneck.practice.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "task_statuses")
public class TaskStatus {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name; // "Новая", "В работе", "На проверке", "Завершена"

    private boolean completed;

    public TaskStatus() {}
    public TaskStatus(String name, boolean completed) {
        this.name = name;
        this.completed = completed;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }
}
