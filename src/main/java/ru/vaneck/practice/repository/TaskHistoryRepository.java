package ru.vaneck.practice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.vaneck.practice.entity.TaskHistory;

public interface TaskHistoryRepository extends JpaRepository<TaskHistory, Long> {
}
