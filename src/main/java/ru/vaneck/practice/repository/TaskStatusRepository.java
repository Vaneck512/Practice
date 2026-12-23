package ru.vaneck.practice.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vaneck.practice.entity.TaskStatus;
import java.util.Optional;

public interface TaskStatusRepository extends JpaRepository<TaskStatus, Long> {
    Optional<TaskStatus> findByName(String name);
}
