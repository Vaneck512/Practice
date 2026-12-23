package ru.vaneck.practice.controller;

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
            @RequestParam(defaultValue = "ADMIN") String role,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long filterUserId,
            @RequestParam(required = false) String filterStatus,
            @RequestParam(defaultValue = "newest") String sort,
            Model model) {

        User currentUser = (userId != null)
                ? userRepo.findById(userId).orElse(null)
                : userRepo.findFirstByRole_Code(role).orElse(null);

        String activeRole = (currentUser != null) ? currentUser.getRole().getCode() : role;
        model.addAttribute("currentUser", currentUser != null ? currentUser.getName() : "Гость");
        model.addAttribute("currentUserId", currentUser != null ? currentUser.getId() : null);
        model.addAttribute("role", activeRole);

        List<Task> activeTasks = taskRepo.findByStatus_CompletedFalse().stream()
                .filter(t -> !activeRole.equals("USER") || (t.getAssignee() != null && currentUser != null && t.getAssignee().getId().equals(currentUser.getId())))
                .filter(t -> filterUserId == null || (t.getAssignee() != null && t.getAssignee().getId().equals(filterUserId)))
                .filter(t -> filterStatus == null || filterStatus.isEmpty() || t.getStatus().getName().equals(filterStatus))
                .sorted(getTaskComparator(sort))
                .toList();

        List<Task> completedTasks = taskRepo.findByStatus_CompletedTrue().stream()
                .filter(t -> !activeRole.equals("USER") || (t.getAssignee() != null && currentUser != null && t.getAssignee().getId().equals(currentUser.getId())))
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

    @GetMapping("/auth")
    public String authPage() { return "auth"; }

    @PostMapping("/login")
    public String login(@RequestParam String email, @RequestParam String password) {
        return userRepo.findByEmail(email)
                .filter(u -> u.getPassword().equals(password))
                .map(u -> "redirect:/?role=" + u.getRole().getCode() + "&userId=" + u.getId())
                .orElse("redirect:/auth?error");
    }

    @PostMapping("/register")
    public String register(@RequestParam String name, @RequestParam String email, @RequestParam String password) {
        if (userRepo.findByEmail(email).isPresent()) return "redirect:/auth?exists";
        Role userRole = roleRepo.findByCode("USER").orElseThrow();
        User u = new User(email, password, userRole);
        u.setProfile(new UserProfile(u, name));
        User saved = userRepo.save(u);
        return "redirect:/?role=USER&userId=" + saved.getId();
    }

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
        User author = (userId != null) ? userRepo.findById(userId).orElse(null) : null;
        TaskStatus initialStatus = statusRepo.findByName("Новая").orElseThrow();

        Task task = new Task(title, description, initialStatus, deadline, assignee, author);
        if (files != null && !files.isEmpty()) {
            String stored = saveUploadedFile(files);
            task.getAttachments().add(new TaskAttachment(task, files.getOriginalFilename(), stored));
        }

        Task saved = taskRepo.save(task);
        historyRepo.save(new TaskHistory(saved, null, "Новая"));
        return buildRedirect(role, userId);
    }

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
        return buildRedirect(role, userId);
    }

    @PostMapping("/tasks/status")
    public String changeStatus(
            @RequestParam Long taskId,
            @RequestParam String status,
            @RequestParam String role,
            @RequestParam(required = false) Long userId) {

        taskRepo.findById(taskId).ifPresent(task -> {
            String oldName = task.getStatus().getName();
            statusRepo.findByName(status).ifPresent(newSt -> {
                task.setStatus(newSt);
                taskRepo.save(task);
                historyRepo.save(new TaskHistory(task, oldName, newSt.getName()));
            });
        });
        return buildRedirect(role, userId);
    }

    @PostMapping("/tasks/complete")
    public String completeTask(
            @RequestParam Long taskId,
            @RequestParam String role,
            @RequestParam(required = false) Long userId) {
        return changeStatus(taskId, "Завершена", role, userId);
    }

    @PostMapping("/tasks/delete")
    public String deleteTask(@RequestParam Long taskId, @RequestParam String role, @RequestParam(required = false) Long userId) {
        taskRepo.findById(taskId).ifPresent(task -> {
            task.getAttachments().forEach(a -> deleteFileFromDisk(a.getStoredName()));
            taskRepo.delete(task);
        });
        return buildRedirect(role, userId);
    }

    @GetMapping("/files/{taskId}")
    public ResponseEntity<Resource> downloadFile(@PathVariable Long taskId) throws IOException {
        Task task = taskRepo.findById(taskId).orElse(null);
        if (task == null || task.getAttachments().isEmpty()) return ResponseEntity.notFound().build();

        TaskAttachment attachment = task.getAttachments().get(0);
        Path filePath = uploadDir.resolve(attachment.getStoredName()).normalize();
        Resource resource = new UrlResource(filePath.toUri());if (!resource.exists()) return ResponseEntity.notFound().build();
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
    @PostMapping("/admin/users/save")
    public String saveUser(
            @RequestParam(required = false) Long id,
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam String role,
            @RequestParam(required = false) String password,
            @RequestParam(required = false) Long currentUserId) {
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
        return buildRedirect("ADMIN", currentUserId);
    }
    @PostMapping("/admin/users/delete")
    public String deleteUser(@RequestParam Long id, @RequestParam(required = false) Long currentUserId) {
        taskRepo.findAll().forEach(t -> {
            boolean changed = false;
            if (t.getAssignee() != null && t.getAssignee().getId().equals(id)) { t.setAssignee(null); changed = true; }
            if (t.getAuthor() != null && t.getAuthor().getId().equals(id)) { t.setAuthor(null); changed = true; }
            if (changed) taskRepo.save(t);
        });
        userRepo.deleteById(id);
        return buildRedirect("ADMIN", currentUserId);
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
    private String buildRedirect(String role, Long userId) {
        return "redirect:/?role=" + role + (userId != null ? "&userId=" + userId : "");
    }
}
