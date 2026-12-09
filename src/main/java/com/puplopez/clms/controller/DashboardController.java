package com.puplopez.clms.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.puplopez.clms.model.Computer;
import com.puplopez.clms.model.LabSchedule;
import com.puplopez.clms.model.Laboratory;
import com.puplopez.clms.model.MaintenanceLog;
import com.puplopez.clms.model.Report;
import com.puplopez.clms.model.User;
import com.puplopez.clms.repository.ComputerRepository;
import com.puplopez.clms.repository.LabScheduleRepository;
import com.puplopez.clms.repository.LaboratoryRepository;
import com.puplopez.clms.repository.MaintenanceLogRepository;
import com.puplopez.clms.repository.ReportRepository;
import com.puplopez.clms.repository.UserRepository;

@Controller
public class DashboardController {

    private static final ZoneId PH_ZONE = ZoneId.of("Asia/Manila");

    @Value("${UPLOAD_DIR:uploads}")
    private String uploadDirPath;

    private final LaboratoryRepository labRepo;
    private final ComputerRepository computerRepo;
    private final ReportRepository reportRepo;
    private final MaintenanceLogRepository logRepo;
    private final UserRepository userRepo;
    private final LabScheduleRepository scheduleRepo;
    private final PasswordEncoder passwordEncoder;

    public DashboardController(LaboratoryRepository labRepo,
                               ComputerRepository computerRepo,
                               ReportRepository reportRepo,
                               MaintenanceLogRepository logRepo,
                               UserRepository userRepo,
                               LabScheduleRepository scheduleRepo,
                               PasswordEncoder passwordEncoder) {
        this.labRepo = labRepo;
        this.computerRepo = computerRepo;
        this.reportRepo = reportRepo;
        this.logRepo = logRepo;
        this.userRepo = userRepo;
        this.scheduleRepo = scheduleRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/request-account")
    public String showRequestAccountPage() {
        return "request-account";
    }

    @PostMapping("/request-account")
    public String submitAccountRequest(@RequestParam String fullName,
                                       @RequestParam String username,
                                       @RequestParam String password,
                                       @RequestParam String confirmPassword,
                                       RedirectAttributes redirectAttributes) {
        String cleanUsername = username.trim().toLowerCase();

        if (!password.equals(confirmPassword)) {
            redirectAttributes.addFlashAttribute("error", "Passwords do not match.");
            return "redirect:/request-account";
        }
        if (password.length() < 6) {
            redirectAttributes.addFlashAttribute("error", "Password must be at least 6 characters.");
            return "redirect:/request-account";
        }
        if (userRepo.existsByUsername(cleanUsername)) {
            redirectAttributes.addFlashAttribute("error", "Username '" + cleanUsername + "' is already taken or pending approval.");
            return "redirect:/request-account";
        }

        User prof = new User();
        prof.setFullName(fullName.trim());
        prof.setUsername(cleanUsername);
        prof.setPassword(passwordEncoder.encode(password));
        prof.setRole("PROFESSOR");
        prof.setStatus("PENDING");
        prof.setEmploymentType("FULL_TIME");
        userRepo.save(prof);

        redirectAttributes.addFlashAttribute("requested", "Access request submitted! Please wait for the ICT Coordinator to approve your account.");
        return "redirect:/login";
    }

    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(required = false) Integer labId,
                            Authentication auth,
                            Model model) {
        model.addAttribute("username", auth.getName());
        userRepo.findByUsername(auth.getName()).ifPresent(u -> model.addAttribute("currentUser", u));

        boolean isCoordinator = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_COORDINATOR"))
                || "ict_admin".equalsIgnoreCase(auth.getName());
        model.addAttribute("isCoordinator", isCoordinator);

        model.addAttribute("laboratories", labRepo.findAll());
        model.addAttribute("computers", computerRepo.findAll());
        model.addAttribute("selectedLabId", labId);

        model.addAttribute("totalCount", computerRepo.count());
        model.addAttribute("workingCount", computerRepo.countByStatus("Working"));
        model.addAttribute("pendingCount", computerRepo.countByStatus("Pending"));
        model.addAttribute("maintenanceCount", computerRepo.countByStatus("Under Maintenance"));
        model.addAttribute("damagedCount", computerRepo.countByStatus("Damaged"));

        List<Report> reports = (labId != null)
                ? reportRepo.findByComputerLaboratoryLabIdOrderByReportDateDesc(labId)
                : reportRepo.findAllByOrderByReportDateDesc();

        List<LabSchedule> schedules = (labId != null)
                ? scheduleRepo.findByLaboratoryLabIdOrderByDayOfWeekAscStartTimeAsc(labId)
                : scheduleRepo.findAllByOrderByDayOfWeekAscStartTimeAsc();

        model.addAttribute("reports", reports);
        model.addAttribute("schedules", schedules);
        model.addAttribute("logs", logRepo.findAllByOrderByMaintenanceDateDesc());
        model.addAttribute("pendingUsers", userRepo.findByStatusOrderByUserIdDesc("PENDING"));
        model.addAttribute("users", userRepo.findByStatusOrderByUserIdDesc("APPROVED"));
        return "dashboard";
    }

    @PostMapping("/coordinator/labs/{labId}/toggle-status")
    public String toggleLabStatus(@PathVariable Integer labId, RedirectAttributes redirectAttributes) {
        Laboratory lab = labRepo.findById(labId).orElseThrow();
        String nextStatus = "Under Maintenance".equalsIgnoreCase(lab.getStatus())
                ? "Operational"
                : "Under Maintenance";
        lab.setStatus(nextStatus);
        labRepo.save(lab);

        redirectAttributes.addFlashAttribute("success", lab.getLabName() + " status set to '" + nextStatus + "'.");
        return "redirect:/dashboard";
    }

    @PostMapping("/coordinator/computers/{computerId}/status")
    public String updateComputerStatus(@PathVariable Integer computerId,
                                       @RequestParam String status,
                                       RedirectAttributes redirectAttributes) {
        Computer computer = computerRepo.findById(computerId).orElseThrow();
        computer.setStatus(status.trim());
        computerRepo.save(computer);

        redirectAttributes.addFlashAttribute("success",
                computer.getComputerNumber() + " (" + computer.getLaboratory().getLabName() + ") updated to '" + status + "'.");
        return "redirect:/dashboard";
    }

    @PostMapping("/reports/submit")
    public String submitReport(@RequestParam Integer labId,
                               @RequestParam String computerNumber,
                               @RequestParam String problemDescription,
                               @RequestParam(required = false) String notes,
                               @RequestParam(value = "attachments", required = false) MultipartFile[] attachments,
                               Authentication auth,
                               RedirectAttributes redirectAttributes) throws IOException {

        Optional<Computer> compOpt = computerRepo.findByLaboratoryLabIdAndComputerNumberIgnoreCase(labId, computerNumber.trim());
        if (compOpt.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "Computer '" + computerNumber + "' not found in the selected laboratory.");
            return "redirect:/dashboard";
        }

        Computer computer = compOpt.get();
        computer.setStatus("Pending");
        computerRepo.save(computer);

        Report report = new Report();
        report.setComputer(computer);
        report.setReportedBy(auth.getName());
        report.setProblemDescription(problemDescription.trim());
        report.setNotes(notes != null && !notes.isBlank() ? notes.trim() : null);
        report.setStatus("Pending");
        report.setReportDate(LocalDateTime.now(PH_ZONE));

        List<String> savedPaths = new ArrayList<>();
        List<String> savedTypes = new ArrayList<>();

        if (attachments != null && attachments.length > 0) {
            Path uploadDir = Paths.get(uploadDirPath);
            Files.createDirectories(uploadDir);

            for (MultipartFile file : attachments) {
                if (file == null || file.isEmpty()) {
                    continue;
                }
                String contentType = file.getContentType();
                if (contentType == null || (!contentType.startsWith("image/") && !contentType.startsWith("video/"))) {
                    continue;
                }

                String originalName = file.getOriginalFilename() != null
                        ? file.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_")
                        : "evidence";
                String filename = UUID.randomUUID() + "_" + originalName;
                Files.copy(file.getInputStream(), uploadDir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);

                savedPaths.add("\"/uploads/" + filename + "\"");
                savedTypes.add("\"" + contentType + "\"");
            }
        }

        if (!savedPaths.isEmpty()) {
            report.setAttachmentPath("[" + String.join(",", savedPaths) + "]");
            report.setAttachmentType("[" + String.join(",", savedTypes) + "]");
        }

        reportRepo.save(report);
        redirectAttributes.addFlashAttribute("success", "Report logged for " + computer.getComputerNumber() + " (" + computer.getLaboratory().getLabName() + ").");
        return "redirect:/dashboard";
    }

    @PostMapping("/coordinator/reports/{reportId}/update")
    public String updateReportStatus(@PathVariable Integer reportId,
                                     @RequestParam String newStatus,
                                     @RequestParam String actionTaken,
                                     @RequestParam(required = false) String resolutionDetails,
                                     Authentication auth,
                                     RedirectAttributes redirectAttributes) {

        Report report = reportRepo.findById(reportId).orElseThrow();
        report.setStatus(newStatus);
        reportRepo.save(report);

        Computer computer = report.getComputer();
        computer.setStatus("Resolved".equals(newStatus) ? "Working" : newStatus);
        computerRepo.save(computer);

        MaintenanceLog log = new MaintenanceLog();
        log.setReport(report);
        log.setCoordinatorName(auth.getName());
        log.setActionTaken(actionTaken.trim());
        log.setResolutionDetails(resolutionDetails != null ? resolutionDetails.trim() : null);
        log.setMaintenanceDate(LocalDateTime.now(PH_ZONE));
        logRepo.save(log);

        redirectAttributes.addFlashAttribute("success", "Updated Report #" + reportId + " to '" + newStatus + "' and recorded maintenance log.");
        redirectAttributes.addFlashAttribute("openSection", "overviewSection");
        return "redirect:/dashboard";
    }

    @PostMapping("/coordinator/schedules/create")
    public String createSchedule(@RequestParam Integer labId,
                                 @RequestParam Integer professorId,
                                 @RequestParam String courseSubject,
                                 @RequestParam String section,
                                 @RequestParam String dayOfWeek,
                                 @RequestParam String startTime,
                                 @RequestParam String endTime,
                                 RedirectAttributes redirectAttributes) {

        Laboratory lab = labRepo.findById(labId).orElse(null);
        User prof = userRepo.findById(professorId).orElse(null);

        if (lab == null || prof == null) {
            redirectAttributes.addFlashAttribute("error", "Invalid laboratory or faculty member selected.");
            return "redirect:/dashboard";
        }

        LabSchedule schedule = new LabSchedule();
        schedule.setLaboratory(lab);
        schedule.setProfessor(prof);
        schedule.setCourseSubject(courseSubject.trim());
        schedule.setSection(section.trim());
        schedule.setDayOfWeek(dayOfWeek.trim());
        schedule.setStartTime(startTime.trim());
        schedule.setEndTime(endTime.trim());
        scheduleRepo.save(schedule);

        redirectAttributes.addFlashAttribute("success", "Added schedule for " + prof.getFullName() + " in " + lab.getLabName() + ".");
        return "redirect:/dashboard";
    }

    @PostMapping("/coordinator/schedules/{scheduleId}/delete")
    public String deleteSchedule(@PathVariable Integer scheduleId, RedirectAttributes redirectAttributes) {
        if (scheduleRepo.existsById(scheduleId)) {
            scheduleRepo.deleteById(scheduleId);
            redirectAttributes.addFlashAttribute("success", "Removed lab class schedule.");
        }
        return "redirect:/dashboard";
    }

    @PostMapping("/coordinator/users/{userId}/approve")
    public String approveUserRequest(@PathVariable Integer userId, RedirectAttributes redirectAttributes) {
        User user = userRepo.findById(userId).orElseThrow();
        user.setStatus("APPROVED");
        if (user.getEmploymentType() == null || user.getEmploymentType().isBlank()) {
            user.setEmploymentType("FULL_TIME");
        }
        userRepo.save(user);
        redirectAttributes.addFlashAttribute("success", "Approved account access for " + user.getFullName() + " (" + user.getUsername() + ").");
        return "redirect:/dashboard";
    }

    @PostMapping("/coordinator/users/{userId}/deny")
    public String denyUserRequest(@PathVariable Integer userId, RedirectAttributes redirectAttributes) {
        User user = userRepo.findById(userId).orElseThrow();
        String name = user.getFullName();
        userRepo.delete(user);
        redirectAttributes.addFlashAttribute("success", "Denied and removed account request for " + name + ".");
        return "redirect:/dashboard";
    }

    @PostMapping("/coordinator/users/create")
    public String createUser(@RequestParam String fullName,
                             @RequestParam String username,
                             @RequestParam String password,
                             @RequestParam String role,
                             @RequestParam(required = false, defaultValue = "FULL_TIME") String employmentType,
                             RedirectAttributes redirectAttributes) {
        String cleanUsername = username.trim().toLowerCase();
        if (userRepo.existsByUsername(cleanUsername)) {
            redirectAttributes.addFlashAttribute("error", "Username '" + cleanUsername + "' already exists.");
            return "redirect:/dashboard";
        }

        User newUser = new User();
        newUser.setFullName(fullName.trim());
        newUser.setUsername(cleanUsername);
        newUser.setPassword(passwordEncoder.encode(password));
        newUser.setRole(role);
        newUser.setStatus("APPROVED");
        newUser.setEmploymentType(employmentType);
        userRepo.save(newUser);

        redirectAttributes.addFlashAttribute("success", "Account created for " + fullName + " (" + cleanUsername + ").");
        return "redirect:/dashboard";
    }

    @PostMapping("/coordinator/users/{userId}/delete")
    public String deleteUser(@PathVariable Integer userId,
                             Authentication auth,
                             RedirectAttributes redirectAttributes) {
        User user = userRepo.findById(userId).orElseThrow();

        if ("ict_admin".equalsIgnoreCase(user.getUsername()) || user.getUsername().equalsIgnoreCase(auth.getName())) {
            redirectAttributes.addFlashAttribute("error", "Cannot remove the primary ICT Coordinator or your active account.");
            return "redirect:/dashboard";
        }

        String deletedName = user.getFullName() + " (" + user.getUsername() + ")";
        userRepo.delete(user);
        redirectAttributes.addFlashAttribute("success", "Removed account for " + deletedName + ".");
        return "redirect:/dashboard";
    }
}