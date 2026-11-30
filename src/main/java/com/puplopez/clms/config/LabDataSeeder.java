package com.puplopez.clms.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.puplopez.clms.model.Computer;
import com.puplopez.clms.model.Laboratory;
import com.puplopez.clms.repository.ComputerRepository;
import com.puplopez.clms.repository.LaboratoryRepository;

@Configuration
public class LabDataSeeder {

    @Bean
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
}