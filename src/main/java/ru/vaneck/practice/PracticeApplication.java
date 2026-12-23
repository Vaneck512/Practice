package ru.vaneck.practice;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.vaneck.practice.entity.*;
import ru.vaneck.practice.repository.*;

import java.time.LocalDate;

@SpringBootApplication(/*exclude = { DataSourceAutoConfiguration.class }*/)
public class PracticeApplication {

    public static void main(String[] args) {
        SpringApplication.run(PracticeApplication.class, args);
    }


//    @Bean
//    public CommandLineRunner initData(
//            RoleRepository roleRepo,
//            UserRepository userRepo,
//            TaskStatusRepository statusRepo,
//            TaskRepository taskRepo,
//            TaskHistoryRepository historyRepo,
//            PasswordEncoder passwordEncoder) {
//        return args -> {
//            if (roleRepo.count() == 0) {
//                Role adminRole = roleRepo.save(new Role("ADMIN"));
//                Role managerRole = roleRepo.save(new Role("MANAGER"));
//                Role userRole = roleRepo.save(new Role("USER"));
//
//                TaskStatus stNew = statusRepo.save(new TaskStatus("Новая", false));
//                TaskStatus stWork = statusRepo.save(new TaskStatus("В работе", false));
//                statusRepo.save(new TaskStatus("На проверке", false));
//                TaskStatus stDone = statusRepo.save(new TaskStatus("Завершена", true));
//
//                User admin = createUserWithProfile(userRepo, "Алексей", "admin@test.ru", passwordEncoder.encode("123"), adminRole);
//                User manager = createUserWithProfile(userRepo, "Мария", "manager@test.ru", passwordEncoder.encode("123"), managerRole);
//                User user = createUserWithProfile(userRepo, "Дмитрий", "user@test.ru", passwordEncoder.encode("123"), userRole);
//
//                Task t1 = taskRepo.save(new Task("Сверстать минималистичный UI", "Сделать адаптацию под роли.", stWork, LocalDate.now().minusDays(1), user, manager));
//                historyRepo.save(new TaskHistory(t1, "Новая", "В работе"));
//
//                taskRepo.save(new Task("Настроить Spring Security", "Подключить BCrypt и защиту ролей.", stNew, LocalDate.now().plusDays(1), manager, admin));
//                taskRepo.save(new Task("Инициализация проекта", "Базовая настройка Gradle.", stDone, LocalDate.now().minusDays(3), user, admin));
//            }
//        };
//    }


    private User createUserWithProfile(UserRepository repo, String name, String email, String pass, Role role) {
        User u = new User(email, pass, role);
        u.setProfile(new UserProfile(u, name));
        return repo.save(u);
    }
}
