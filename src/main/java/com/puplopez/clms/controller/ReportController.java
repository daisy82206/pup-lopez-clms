package com.puplopez.clms.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.puplopez.clms.model.Computer;
import com.puplopez.clms.model.Report;
import com.puplopez.clms.repository.ComputerRepository;
import com.puplopez.clms.repository.ReportRepository;

import jakarta.servlet.http.HttpSession;

@Controller
public class ReportController {

    private final ReportRepository reportRepository;
    private final ComputerRepository computerRepository;

    public ReportController(ReportRepository reportRepository, ComputerRepository computerRepository) {
        this.reportRepository = reportRepository;
        this.computerRepository = computerRepository;
    }

    @PostMapping("/reports/submit")
    public String submitReport(
            @RequestParam("computerId") Integer computerId,
            @RequestParam("problemDescription") String problemDescription,
            @RequestParam(value = "notes", required = false) String notes,
            @RequestParam(value = "attachments", required = false) MultipartFile[] attachments,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        try {
            Computer computer = computerRepository.findById(computerId)
                    .orElseThrow(() -> new IllegalArgumentException("Invalid computer ID"));

            String reportedBy = (String) session.getAttribute("fullName");
            if (reportedBy == null || reportedBy.isBlank()) {
                reportedBy = "Faculty User";
            }

            List<String> savedPaths = new ArrayList<>();
            List<String> savedTypes = new ArrayList<>();

            if (attachments != null && attachments.length > 0) {
                Path uploadDir = Paths.get("uploads");
                if (!Files.exists(uploadDir)) {
                    Files.createDirectories(uploadDir);
                }

                for (MultipartFile file : attachments) {
                    if (file == null || file.isEmpty()) {
                        continue;
                    }

                    String contentType = file.getContentType();
                    if (contentType == null || (!contentType.startsWith("image/") && !contentType.startsWith("video/"))) {
                        continue;
                    }

                    String originalFilename = file.getOriginalFilename();
                    String ext = "";
                    if (originalFilename != null && originalFilename.contains(".")) {
                        ext = originalFilename.substring(originalFilename.lastIndexOf(".")).toLowerCase();
                    }

                    String storedFilename = UUID.randomUUID() + ext;
                    Path targetPath = uploadDir.resolve(storedFilename);
                    Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);

                    savedPaths.add("\"/uploads/" + storedFilename + "\"");
                    savedTypes.add("\"" + contentType + "\"");
                }
            }

            Report report = new Report();
            report.setComputer(computer);
            report.setReportedBy(reportedBy);
            report.setProblemDescription(problemDescription);
            report.setNotes(notes);
            report.setStatus("Pending");

            if (!savedPaths.isEmpty()) {
                report.setAttachmentPath("[" + String.join(",", savedPaths) + "]");
                report.setAttachmentType("[" + String.join(",", savedTypes) + "]");
            }

            reportRepository.save(report);

            computer.setStatus("For Maintenance");
            computerRepository.save(computer);

            redirectAttributes.addFlashAttribute("successMessage", "Incident report submitted successfully!");
        } catch (IOException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "Failed to upload evidence files: " + e.getMessage());
        }

        return "redirect:/dashboard";
    }
}