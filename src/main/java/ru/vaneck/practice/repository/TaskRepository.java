package ru.vaneck.practice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.vaneck.practice.entity.Task;
import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByStatusNot(String status);
    List<Task> findByStatus(String status);
}
