package ru.vaneck.practice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.vaneck.practice.entity.User;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    Optional<User> findFirstByRole_Code(String code);
}