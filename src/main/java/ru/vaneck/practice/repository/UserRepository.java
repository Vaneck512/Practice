package ru.vaneck.practice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.vaneck.practice.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

}
