package ru.vaneck.practice.controller;

import jakarta.servlet.http.HttpSession;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.vaneck.practice.entity.*;
import ru.vaneck.practice.repository.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Controller
public class PageController {

    private final UserRepository userRepo;
    private final RoleRepository roleRepo;
    private final TaskRepository taskRepo;
    private final TaskStatusRepository statusRepo;
    private final TaskHistoryRepository historyRepo;
    private final Path uploadDir = Paths.get("uploads");

    public PageController(UserRepository userRepo, RoleRepository roleRepo, TaskRepository taskRepo,
                          TaskStatusRepository statusRepo, TaskHistoryRepository historyRepo) {
        this.userRepo = userRepo;
        this.roleRepo = roleRepo;
        this.taskRepo = taskRepo;
        this.statusRepo = statusRepo;
        this.historyRepo = historyRepo;
        try { Files.createDirectories(uploadDir); } catch (IOException ignored) {}
    }

    @GetMapping("/")
    public String workspace(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Long filterUserId,
            @RequestParam(required = false) String filterStatus,
            @RequestParam(defaultValue = "newest") String sort,
            HttpSession session,
            Model model) {

        // 1. Если перешли по демо-ссылке /?role=USER — запоминаем выбранного юзера в сессии
        if (role != null) {
            userRepo.findFirstByRole_Code(role).ifPresent(u -> session.setAttribute("USER_ID", u.getId()));
        }

        // 2. Достаём ID текущего пользователя из сессии (если пусто — берём первого ADMIN)
        Long sessionUserId = (Long) session.getAttribute("USER_ID");
        User currentUser = (sessionUserId != null)
                ? userRepo.findById(sessionUserId).orElse(null)
                : null;

        if (currentUser == null) {
            currentUser = userRepo.findFirstByRole_Code("ADMIN")
                    .orElseGet(() -> userRepo.findAll().stream().findFirst().orElse(null));
            if (currentUser != null) {
                session.setAttribute("USER_ID", currentUser.getId());
            }
        }

        String activeRole = (currentUser != null) ? currentUser.getRole().getCode() : "USER";
        Long currentUserId = (currentUser != null) ? currentUser.getId() : null;

        model.addAttribute("currentUser", currentUser != null ? currentUser.getName() : "Гость");
        model.addAttribute("currentUserId", currentUserId);
        model.addAttribute("role", activeRole);

        // 3. Фильтрация и сортировка задач
        List<Task> activeTasks = taskRepo.findByStatus_CompletedFalse().stream()
                .filter(t -> !activeRole.equals("USER") || (t.getAssignee() != null && currentUserId != null && t.getAssignee().getId().equals(currentUserId)))
                .filter(t -> filterUserId == null || (t.getAssignee() != null && t.getAssignee().getId().equals(filterUserId)))
                .filter(t -> filterStatus == null || filterStatus.isEmpty() || t.getStatus().getName().equals(filterStatus))
                .sorted(getTaskComparator(sort))
                .toList();

        List<Task> completedTasks = taskRepo.findByStatus_CompletedTrue().stream()
                .filter(t -> !activeRole.equals("USER") || (t.getAssignee() != null && currentUserId != null && t.getAssignee().getId().equals(currentUserId)))
                .toList();

        model.addAttribute("activeTasks", activeTasks);
        model.addAttribute("completedTasks", completedTasks);
        model.addAttribute("users", userRepo.findAll());
        model.addAttribute("selectedUserId", filterUserId);
        model.addAttribute("selectedStatus", filterStatus);
        model.addAttribute("selectedSort", sort);

        return "index";
    }

    private Comparator<Task> getTaskComparator(String sort) {
        return switch (sort) {
            case "deadline" -> Comparator.comparing(Task::getDeadline, Comparator.nullsLast(Comparator.naturalOrder()));
            case "assignee" -> Comparator.comparing(t -> t.getAssignee() != null ? t.getAssignee().getName() : "");
            case "status" -> Comparator.comparing(t -> t.getStatus().getName());
            default -> Comparator.comparing(Task::getId).reversed();
        };
    }

    // --- Авторизация и выход через сессию ---

    @GetMapping("/auth")
    public String authPage() { return "auth"; }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/auth";
    }

    @PostMapping("/login")
    public String login(@RequestParam String email, @RequestParam String password, HttpSession session) {
        return userRepo.findByEmail(email)
                .filter(u -> u.getPassword().equals(password))
                .map(u -> {
                    session.setAttribute("USER_ID", u.getId());
                    return "redirect:/";
                })
                .orElse("redirect:/auth?error");
    }

    @PostMapping("/register")
    public String register(@RequestParam String name, @RequestParam String email, @RequestParam String password, HttpSession session) {
        if (userRepo.findByEmail(email).isPresent()) return "redirect:/auth?exists";
        Role userRole = roleRepo.findByCode("USER").orElseThrow();
        User u = new User(email, password, userRole);
        u.setProfile(new UserProfile(u, name));
        User saved = userRepo.save(u);
        session.setAttribute("USER_ID", saved.getId());
        return "redirect:/";
    }

    // --- Действия с задачами (без передачи role/userId в формах) ---

    @PostMapping("/tasks/create")
    public String createTask(
            @RequestParam String title,
            @RequestParam(required = false) String description,
            @RequestParam Long assigneeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deadline,
            @RequestParam(required = false) MultipartFile files,
            HttpSession session) throws IOException {

        Long authorId = (Long) session.getAttribute("USER_ID");
        User assignee = userRepo.findById(assigneeId).orElse(null);
        User author = (authorId != null) ? userRepo.findById(authorId).orElse(null) : null;
        TaskStatus initialStatus = statusRepo.findByName("Новая").orElseThrow();

        Task task = new Task(title, description, initialStatus, deadline, assignee, author);
        if (files != null && !files.isEmpty()) {
            String stored = saveUploadedFile(files);
            task.getAttachments().add(new TaskAttachment(task, files.getOriginalFilename(), stored));
        }

        Task saved = taskRepo.save(task);
        historyRepo.save(new TaskHistory(saved, null, "Новая"));
        return "redirect:/";
    }

    @PostMapping("/tasks/update")
    public String updateTask(
            @RequestParam Long taskId,
            @RequestParam String title,
            @RequestParam(required = false) String description,
            @RequestParam Long assigneeId,
            @RequestParam String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deadline,
            @RequestParam(required = false) MultipartFile files) throws IOException {

        Task task = taskRepo.findById(taskId).orElse(null);
        if (task != null) {
            String oldStatusName = task.getStatus().getName();
            TaskStatus newStatus = statusRepo.findByName(status).orElse(task.getStatus());

            task.setTitle(title);
            task.setDescription(description);
            task.setStatus(newStatus);
            task.setDeadline(deadline);
            task.setAssignee(userRepo.findById(assigneeId).orElse(null));

            if (files != null && !files.isEmpty()) {
                task.getAttachments().forEach(a -> deleteFileFromDisk(a.getStoredName()));
                task.getAttachments().clear();
                String stored = saveUploadedFile(files);
                task.getAttachments().add(new TaskAttachment(task, files.getOriginalFilename(), stored));
            }
            taskRepo.save(task);

            if (!oldStatusName.equals(newStatus.getName())) {
                historyRepo.save(new TaskHistory(task, oldStatusName, newStatus.getName()));
            }
        }
        return "redirect:/";
    }

    @PostMapping("/tasks/status")
    public String changeStatus(@RequestParam Long taskId, @RequestParam String status) {
        taskRepo.findById(taskId).ifPresent(task -> {
            String oldName = task.getStatus().getName();
            statusRepo.findByName(status).ifPresent(newSt -> {
                task.setStatus(newSt);
                taskRepo.save(task);
                historyRepo.save(new TaskHistory(task, oldName, newSt.getName()));
            });
        });
        return "redirect:/";
    }

    @PostMapping("/tasks/complete")
    public String completeTask(@RequestParam Long taskId) {
        return changeStatus(taskId, "Завершена");
    }

    @PostMapping("/tasks/delete")
    public String deleteTask(@RequestParam Long taskId) {taskRepo.findById(taskId).ifPresent(task -> {
        task.getAttachments().forEach(a -> deleteFileFromDisk(a.getStoredName()));
        taskRepo.delete(task);
    });
        return "redirect:/";
    }
    // --- Файлы ---
    @GetMapping("/files/{taskId}")
    public ResponseEntity downloadFile(@PathVariable Long taskId) throws IOException {
        Task task = taskRepo.findById(taskId).orElse(null);
        if (task == null || task.getAttachments().isEmpty()) return ResponseEntity.notFound().build();
        TaskAttachment attachment = task.getAttachments().get(0);
        Path filePath = uploadDir.resolve(attachment.getStoredName()).normalize();
        Resource resource = new UrlResource(filePath.toUri());
        if (!resource.exists()) return ResponseEntity.notFound().build();
        String contentType = Files.probeContentType(filePath);
        if (contentType == null) contentType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        ContentDisposition disposition = ContentDisposition.inline()
                .filename(attachment.getOriginalName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(resource);
    }
    // --- Админ-панель (управление пользователями) ---
    @PostMapping("/admin/users/save")
    public String saveUser(
            @RequestParam(required = false) Long id,
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam String role,
            @RequestParam(required = false) String password) {
        Role roleEntity = roleRepo.findByCode(role).orElseThrow();
        User user = (id != null) ? userRepo.findById(id).orElse(new User()) : new User();
        user.setEmail(email);
        user.setRole(roleEntity);
        if (user.getProfile() == null) {
            user.setProfile(new UserProfile(user, name));
        } else {
            user.getProfile().setFullName(name);
        }
        if (password != null && !password.isBlank()) {
            user.setPassword(password);
        } else if (user.getPassword() == null) {
            user.setPassword("12345");
        }
        userRepo.save(user);
        return "redirect:/";
    }
    @PostMapping("/admin/users/delete")
    public String deleteUser(@RequestParam Long id, HttpSession session) {
        Long currentUserId = (Long) session.getAttribute("USER_ID");
        if (currentUserId != null && currentUserId.equals(id)) {
            return "redirect:/"; // Защита от удаления самого себя
        }
        taskRepo.findAll().forEach(t -> {
            boolean changed = false;
            if (t.getAssignee() != null && t.getAssignee().getId().equals(id)) { t.setAssignee(null); changed = true; }
            if (t.getAuthor() != null && t.getAuthor().getId().equals(id)) { t.setAuthor(null); changed = true; }
            if (changed) taskRepo.save(t);
        });
        userRepo.deleteById(id);
        return "redirect:/";
    }
    private String saveUploadedFile(MultipartFile file) throws IOException {
        String storedName = UUID.randomUUID() + "_" + file.getOriginalFilename();
        Files.copy(file.getInputStream(), uploadDir.resolve(storedName), StandardCopyOption.REPLACE_EXISTING);
        return storedName;
    }
    private void deleteFileFromDisk(String storedFileName) {
        if (storedFileName != null) {
            try { Files.deleteIfExists(uploadDir.resolve(storedFileName)); } catch (IOException ignored) {}
        }
    }
}
