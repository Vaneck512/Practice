package ru.vaneck.practice;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import ru.vaneck.practice.entity.Task;
import ru.vaneck.practice.entity.User;
import ru.vaneck.practice.repository.TaskRepository;
import ru.vaneck.practice.repository.UserRepository;

import java.time.LocalDate;

@SpringBootApplication(/*exclude = { DataSourceAutoConfiguration.class }*/)
public class PracticeApplication {

    public static void main(String[] args) {
        SpringApplication.run(PracticeApplication.class, args);
    }


    @Bean
    public CommandLineRunner initData(UserRepository userRepo, TaskRepository taskRepo) {
        return args -> {
            // Внутри CommandLineRunner initData:
            if (userRepo.count() == 0) {
                User admin = userRepo.save(new User("Алексей", "admin@test.ru", "123", "ADMIN"));
                User manager = userRepo.save(new User("Мария", "manager@test.ru", "123", "MANAGER"));
                User user = userRepo.save(new User("Дмитрий", "user@test.ru", "123", "USER"));

                // Просроченная задача (вчера) -> будет красной
                taskRepo.save(new Task("Сверстать минималистичный UI", "Сделать адаптацию под роли.", "В работе", "ui_draft.fig", LocalDate.now().minusDays(1), user));
                // Срочная задача (завтра) -> будет жёлтой
                taskRepo.save(new Task("Настроить PostgreSQL", "Проверить создание таблиц JPA.", "Новая", "schema.pdf", LocalDate.now().plusDays(1), manager));
                // Обычная задача (через неделю) -> нейтральный цвет
                taskRepo.save(new Task("Добавить выгрузку отчётов", "Экспорт в Excel для менеджера.", "Новая", null, LocalDate.now().plusDays(7), user));
                // Завершённая задача
                taskRepo.save(new Task("Инициализация проекта", "Базовая настройка Gradle.", "Завершена", "init.txt", LocalDate.now().minusDays(3), user));
            }

        };
    }
}
