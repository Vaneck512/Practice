package ru.vaneck.practice;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import ru.vaneck.practice.entity.User;
import ru.vaneck.practice.repository.UserRepository;

@SpringBootApplication(/*exclude = { DataSourceAutoConfiguration.class }*/)
public class PracticeApplication {

    public static void main(String[] args) {
        SpringApplication.run(PracticeApplication.class, args);
    }

    @Bean
    public CommandLineRunner demo(UserRepository repository) {
        return args -> {
            repository.save(new User("Алексей"));
            repository.save(new User("Мария"));

            System.out.println("Все пользователи в БД:");
            repository.findAll().forEach(u -> System.out.println(u.getId() + ": " + u.getName()));
        };
    }
}
