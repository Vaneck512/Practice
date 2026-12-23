package ru.vaneck.practice.controller;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import ru.vaneck.practice.entity.Task;
import ru.vaneck.practice.entity.User;
import ru.vaneck.practice.repository.TaskRepository;
import ru.vaneck.practice.repository.UserRepository;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Controller
public class PageController {

    private final UserRepository userRepo;
    private final TaskRepository taskRepo;

    private final Path uploadDir = Paths.get("uploads");

    public PageController(UserRepository userRepo, TaskRepository taskRepo) {
        this.userRepo = userRepo;
        this.taskRepo = taskRepo;
        try {
            Files.createDirectories(uploadDir); // Создаст папку uploads/ в корне проекта, если её нет
        } catch (IOException e) {
            throw new RuntimeException("Не удалось создать папку uploads", e);
        }
    }

    @GetMapping("/")
    public String workspace(
            @RequestParam(defaultValue = "ADMIN") String role,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long filterUserId,
            @RequestParam(required = false) String filterStatus,
            @RequestParam(defaultValue = "newest") String sort,
            Model model) {

        User currentUser = (userId != null)
                ? userRepo.findById(userId).orElse(null)
                : userRepo.findFirstByRole(role).orElse(null);

        String activeRole = (currentUser != null) ? currentUser.getRole() : role;
        model.addAttribute("currentUser", currentUser != null ? currentUser.getName() : "Гость");
        model.addAttribute("currentUserId", currentUser != null ? currentUser.getId() : null);
        model.addAttribute("role", activeRole);

        List<Task> activeTasks = taskRepo.findByStatusNot("Завершена").stream()
                .filter(t -> !activeRole.equals("USER") || (t.getAssignee() != null && currentUser != null && t.getAssignee().getId().equals(currentUser.getId())))
                .filter(t -> filterUserId == null || (t.getAssignee() != null && t.getAssignee().getId().equals(filterUserId)))
                .filter(t -> filterStatus == null || filterStatus.isEmpty() || t.getStatus().equals(filterStatus))
                .sorted(getTaskComparator(sort))
                .toList();

        List<Task> completedTasks = taskRepo.findByStatus("Завершена").stream()
                .filter(t -> !activeRole.equals("USER") || (t.getAssignee() != null && currentUser != null && t.getAssignee().getId().equals(currentUser.getId())))
                .toList();

        model.addAttribute("activeTasks", activeTasks);
        model.addAttribute("completedTasks", completedTasks);
        model.addAttribute("users", userRepo.findAll());
        model.addAttribute("selectedUserId", filterUserId);
        model.addAttribute("selectedStatus", filterStatus);
        model.addAttribute("selectedSort", sort);

        return "index"; // Ваше имя шаблона (index.html)
    }

    private Comparator<Task> getTaskComparator(String sort) {
        return switch (sort) {
            case "deadline" -> Comparator.comparing(Task::getDeadline, Comparator.nullsLast(Comparator.naturalOrder()));
            case "assignee" -> Comparator.comparing(t -> t.getAssignee() != null ? t.getAssignee().getName() : "");
            case "status" -> Comparator.comparing(Task::getStatus);
            default -> Comparator.comparing(Task::getId).reversed();
        };
    }

    @GetMapping("/auth")
    public String authPage() {
        return "auth";
    }

    @PostMapping("/login")
    public String login(@RequestParam String email, @RequestParam String password) {
        return userRepo.findByEmail(email)
                .filter(u -> u.getPassword().equals(password))
                .map(u -> "redirect:/?role=" + u.getRole() + "&userId=" + u.getId())
                .orElse("redirect:/auth?error");
    }

    @PostMapping("/register")
    public String register(@RequestParam String name, @RequestParam String email, @RequestParam String password) {
        if (userRepo.findByEmail(email).isPresent()) {
            return "redirect:/auth?exists";
        }
        User saved = userRepo.save(new User(name, email, password, "USER"));
        return "redirect:/?role=USER&userId=" + saved.getId();
    }

    // Создание задачи с сохранением файла на диск
    @PostMapping("/tasks/create")
    public String createTask(
            @RequestParam String title,
            @RequestParam(required = false) String description,
            @RequestParam Long assigneeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deadline,
            @RequestParam(required = false) MultipartFile files,
            @RequestParam String role,
            @RequestParam(required = false) Long userId) throws IOException {

        User assignee = userRepo.findById(assigneeId).orElse(null);
        Task task = new Task(title, description, "Новая", null, deadline, assignee);

        if (files != null && !files.isEmpty()) {
            task.setFileName(files.getOriginalFilename());
            task.setStoredFileName(saveUploadedFile(files));
        }

        taskRepo.save(task);
        return buildRedirect(role, userId);
    }

    // Редактирование задачи (с заменой файла на диске)
    @PostMapping("/tasks/update")
    public String updateTask(
            @RequestParam Long taskId,
            @RequestParam String title,
            @RequestParam(required = false) String description,
            @RequestParam Long assigneeId,
            @RequestParam String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deadline,
            @RequestParam(required = false) MultipartFile files,
            @RequestParam String role,
            @RequestParam(required = false) Long userId) throws IOException {

        Task task = taskRepo.findById(taskId).orElse(null);
        if (task != null) {
            task.setTitle(title);
            task.setDescription(description);
            task.setStatus(status);
            task.setDeadline(deadline);
            task.setAssignee(userRepo.findById(assigneeId).orElse(null));

            if (files != null && !files.isEmpty()) {
                deleteFileFromDisk(task.getStoredFileName()); // Удаляем старый файл
                task.setFileName(files.getOriginalFilename());
                task.setStoredFileName(saveUploadedFile(files));
            }
            taskRepo.save(task);
        }
        return buildRedirect(role, userId);
    }

    // Удаление задачи вместе с файлом
    @PostMapping("/tasks/delete")
    public String deleteTask(
            @RequestParam Long taskId,
            @RequestParam String role,
            @RequestParam(required = false) Long userId) {

        taskRepo.findById(taskId).ifPresent(task -> {
            deleteFileFromDisk(task.getStoredFileName());
            taskRepo.delete(task);
        });
        return buildRedirect(role, userId);
    }

    // Скачивание / открытие файла по клику
    @GetMapping("/files/{taskId}")
    public ResponseEntity<Resource> downloadFile(@PathVariable Long taskId) throws IOException {
        Task task = taskRepo.findById(taskId).orElse(null);
        if (task == null || task.getStoredFileName() == null) {
            return ResponseEntity.notFound().build();
        }

        Path filePath = uploadDir.resolve(task.getStoredFileName()).normalize();
        Resource resource = new UrlResource(filePath.toUri());

        if (!resource.exists()) {
            return ResponseEntity.notFound().build();
        }

        // Определяем тип файла (чтобы PDF и картинки открывались прямо в браузере, а архивы скачивались)
        String contentType = Files.probeContentType(filePath);
        if (contentType == null) {
            contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }

        // inline — браузер откроет PDF/картинку/текст в новой вкладке; attachment — сразу скачает
        ContentDisposition disposition = ContentDisposition.inline()
                .filename(task.getFileName(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(resource);
    }

    // Вспомогательные методы работы с диском
    private String saveUploadedFile(MultipartFile file) throws IOException {
        String storedName = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Files.copy(file.getInputStream(), uploadDir.resolve(storedName), StandardCopyOption.REPLACE_EXISTING);
        return storedName;
    }

    private void deleteFileFromDisk(String storedFileName) {
        if (storedFileName == null) return;
        try {
            Files.deleteIfExists(uploadDir.resolve(storedFileName));
        } catch (IOException ignored) {}
    }

    @PostMapping("/tasks/status")
    public String changeStatus(
            @RequestParam Long taskId,
            @RequestParam String status,
            @RequestParam String role,
            @RequestParam(required = false) Long userId) {

        taskRepo.findById(taskId).ifPresent(task -> {
            task.setStatus(status);
            taskRepo.save(task);
        });
        return buildRedirect(role, userId);
    }

    @PostMapping("/tasks/complete")
    public String completeTask(
            @RequestParam Long taskId,
            @RequestParam String role,
            @RequestParam(required = false) Long userId) {

        taskRepo.findById(taskId).ifPresent(task -> {
            task.setStatus("Завершена");
            taskRepo.save(task);
        });
        return buildRedirect(role, userId);
    }

    @PostMapping("/admin/users/save")
    public String saveUser(
            @RequestParam(required = false) Long id,
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam String role,
            @RequestParam(required = false) String password,
            @RequestParam(required = false) Long currentUserId) {

        User user = (id != null) ? userRepo.findById(id).orElse(new User()) : new User();
        user.setName(name);
        user.setEmail(email);
        user.setRole(role);
        if (password != null && !password.isBlank()) {
            user.setPassword(password);
        } else if (user.getPassword() == null) {
            user.setPassword("12345");
        }
        userRepo.save(user);
        return buildRedirect("ADMIN", currentUserId);
    }

    @PostMapping("/admin/users/delete")
    public String deleteUser(@RequestParam Long id, @RequestParam(required = false) Long currentUserId) {
        taskRepo.findAll().stream()
                .filter(t -> t.getAssignee() != null && t.getAssignee().getId().equals(id))
                .forEach(t -> { t.setAssignee(null); taskRepo.save(t); });

        userRepo.deleteById(id);
        return buildRedirect("ADMIN", currentUserId);
    }

    private String buildRedirect(String role, Long userId) {
        return "redirect:/?role=" + role + (userId != null ? "&userId=" + userId : "");
    }
}
