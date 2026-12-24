package ru.vaneck.practice.repository;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.vaneck.practice.entity.TaskAttachment;

public interface TaskAttachmentRepository extends JpaRepository<TaskAttachment, Long> {}
