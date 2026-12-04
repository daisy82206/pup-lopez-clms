package com.puplopez.clms.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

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

    private record SeedSchedule(
            String labName,
            String username,
            String courseSubject,
            String section,
            String dayOfWeek,
            String startTime,
            String endTime
    ) {}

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
    public CommandLineRunner seedInitialLabSchedules(
            LabScheduleRepository scheduleRepo,
            LaboratoryRepository labRepo,
            UserRepository userRepo) {
        return args -> {
            if (scheduleRepo.count() > 0) {
                return;
            }

            String defaultSection = "BSIT";

            List<SeedSchedule> schedules = List.of(
                // WEDNESDAY
                new SeedSchedule("Laboratory 1", "jjsinoy", "Applications Development", defaultSection, "Wednesday", "07:30 AM", "12:30 PM"),
                new SeedSchedule("Laboratory 3", "tloreto", "Multimedia", defaultSection, "Wednesday", "01:00 PM", "06:00 PM"),
                new SeedSchedule("Laboratory 2", "rdanulao", "Database Administration", defaultSection, "Wednesday", "06:00 PM", "09:00 PM"),

                // FRIDAY
                new SeedSchedule("Laboratory 1", "jjsinoy", "Mobile Application", defaultSection, "Friday", "07:30 AM", "12:30 PM"),
                new SeedSchedule("Laboratory 2", "ioobmerga", "Fundamentals of Research", defaultSection, "Friday", "04:30 PM", "07:30 PM"),

                // SATURDAY
                new SeedSchedule("Laboratory 2", "rdanulao", "Database Administration", defaultSection, "Saturday", "07:00 PM", "09:00 PM")
            );

            for (SeedSchedule s : schedules) {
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