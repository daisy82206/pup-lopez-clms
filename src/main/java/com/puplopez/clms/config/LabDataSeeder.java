package com.puplopez.clms.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.puplopez.clms.model.Computer;
import com.puplopez.clms.model.LabSchedule;
import com.puplopez.clms.model.Laboratory;
import com.puplopez.clms.model.User;
import com.puplopez.clms.repository.ComputerRepository;
import com.puplopez.clms.repository.LabScheduleRepository;
import com.puplopez.clms.repository.LaboratoryRepository;
import com.puplopez.clms.repository.UserRepository;

@Configuration
public class LabDataSeeder {

    private record SeedAccount(String fullName, String username, String role, String employmentType) {}
    private record SeedSchedule(String labName, String username, String courseSubject, String section, String dayOfWeek, String startTime, String endTime) {}

    @Bean
    @Order(1)
    public CommandLineRunner seedLabsAndComputers(LaboratoryRepository labRepo, ComputerRepository computerRepo) {
        return args -> {
            Map<String, Integer> labPcCounts = new LinkedHashMap<>();
            labPcCounts.put("Laboratory 1", 24);
            labPcCounts.put("Laboratory 2", 22);
            labPcCounts.put("Laboratory 3", 27);

            for (Map.Entry<String, Integer> entry : labPcCounts.entrySet()) {
                String labName = entry.getKey();
                int targetCount = entry.getValue();

                Laboratory lab = labRepo.findAll().stream()
                        .filter(l -> l.getLabName() != null && l.getLabName().equalsIgnoreCase(labName))
                        .findFirst()
                        .orElseGet(() -> {
                            Laboratory newLab = new Laboratory();
                            newLab.setLabName(labName);
                            return labRepo.save(newLab);
                        });

                for (int i = 1; i <= targetCount; i++) {
                    String pcNum = String.format("PC-%02d", i);
                    boolean exists = computerRepo
                            .findByLaboratoryLabIdAndComputerNumberIgnoreCase(lab.getLabId(), pcNum)
                            .isPresent();

                    if (!exists) {
                        Computer pc = new Computer();
                        pc.setLaboratory(lab);
                        pc.setComputerNumber(pcNum);
                        pc.setStatus("Working");
                        computerRepo.save(pc);
                    }
                }
            }
        };
    }

    @Bean
    @Order(2)
    public CommandLineRunner seedFacultyAndCoordinatorUsers(UserRepository userRepo, PasswordEncoder passwordEncoder) {
        return args -> {
            String defaultPassword = passwordEncoder.encode("Changeme123!");

            List<SeedAccount> accounts = List.of(
                new SeedAccount("Marie Andrea E. Zurbano", "mazurbano", "COORDINATOR", "LAB_HEAD"),
                new SeedAccount("Icon O. Obmerga", "ioobmerga", "PROFESSOR", "FULL_TIME"),
                new SeedAccount("Mark Vence V. Dungca", "mvdungca", "PROFESSOR", "FULL_TIME"),
                new SeedAccount("Lynel P. Tabien", "lptabien", "PROFESSOR", "FULL_TIME"),
                new SeedAccount("Rosario D. Anulao", "rdanulao", "PROFESSOR", "PART_TIME"),
                new SeedAccount("Mario S. Enteria", "msenteria", "PROFESSOR", "PART_TIME"),
                new SeedAccount("Jan Jamer S. Inoy", "jjsinoy", "PROFESSOR", "PART_TIME"),
                new SeedAccount("Tito Loreto", "tloreto", "PROFESSOR", "FULL_TIME")
            );

            for (SeedAccount acc : accounts) {
                userRepo.findByUsername(acc.username()).ifPresentOrElse(existing -> {
                    if (existing.getEmploymentType() == null || existing.getEmploymentType().isBlank()) {
                        existing.setEmploymentType(acc.employmentType());
                        userRepo.save(existing);
                    }
                }, () -> {
                    User user = new User();
                    user.setFullName(acc.fullName());
                    user.setUsername(acc.username());
                    user.setPassword(defaultPassword);
                    user.setRole(acc.role());
                    user.setStatus("APPROVED");
                    user.setEmploymentType(acc.employmentType());
                    userRepo.save(user);
                });
            }
        };
    }

    @Bean
    @Order(3)
    public CommandLineRunner seedInitialLabSchedules(
            LabScheduleRepository scheduleRepo,
            LaboratoryRepository labRepo,
            UserRepository userRepo) {
        return args -> {
            if (scheduleRepo.count() > 0) {
                return;
            }

            List<SeedSchedule> samples = List.of(
                new SeedSchedule("Laboratory 1", "ioobmerga", "COMP 009 - Object Oriented Programming", "BSIT 2-1", "Monday", "08:00 AM", "11:00 AM"),
                new SeedSchedule("Laboratory 2", "mvdungca", "COMP 015 - Information Management", "BSIT 2-2", "Tuesday", "01:00 PM", "04:00 PM"),
                new SeedSchedule("Laboratory 3", "lptabien", "COMP 017 - Multimedia", "BSIT 3-1", "Wednesday", "09:00 AM", "12:00 PM"),
                new SeedSchedule("Laboratory 1", "rdanulao", "COMP 006 - Data Structures and Algorithms", "BSIT 2-1", "Thursday", "02:00 PM", "05:00 PM"),
                new SeedSchedule("Laboratory 2", "msenteria", "COMP 012 - Network Administration", "BSIT 3-2", "Friday", "08:00 AM", "11:00 AM"),
                new SeedSchedule("Laboratory 3", "jjsinoy", "COMP 014 - Web Development", "BSIT 2-2", "Saturday", "09:00 AM", "12:00 PM"),
                new SeedSchedule("Laboratory 1", "tloreto", "COMP 019 - Capstone Project 1", "BSIT 4-1", "Saturday", "01:00 PM", "04:00 PM")
            );

            for (SeedSchedule s : samples) {
                Laboratory lab = labRepo.findAll().stream()
                        .filter(l -> l.getLabName() != null && l.getLabName().equalsIgnoreCase(s.labName()))
                        .findFirst()
                        .orElse(null);
                User prof = userRepo.findByUsername(s.username()).orElse(null);

                if (lab != null && prof != null) {
                    LabSchedule sched = new LabSchedule();
                    sched.setLaboratory(lab);
                    sched.setProfessor(prof);
                    sched.setCourseSubject(s.courseSubject());
                    sched.setSection(s.section());
                    sched.setDayOfWeek(s.dayOfWeek());
                    sched.setStartTime(s.startTime());
                    sched.setEndTime(s.endTime());
                    scheduleRepo.save(sched);
                }
            }
        };
    }
}