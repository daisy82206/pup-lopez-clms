package com.puplopez.clms.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.puplopez.clms.repository.UserRepository;

@Configuration
public class PasswordResetSeeder {

    @Bean
    @Order(3)
    public CommandLineRunner resetProfessorPasswords(UserRepository userRepo, PasswordEncoder passwordEncoder) {
        return args -> {
            Map<String, String> professorPasswords = new LinkedHashMap<>();
            professorPasswords.put("tloreto", "Loreto#2026");
            professorPasswords.put("jjsinoy", "Inoy#2026");
            professorPasswords.put("msenteria", "Enteria#2026");
            professorPasswords.put("rdanulao", "Anulao#2026");
            professorPasswords.put("lptabien", "Tabien#2026");
            professorPasswords.put("mvdungca", "Dungca#2026");
            professorPasswords.put("ioobmerga", "Obmerga#2026");

            professorPasswords.forEach((username, rawPassword) ->
                userRepo.findByUsername(username).ifPresent(user -> {
                    user.setPassword(passwordEncoder.encode(rawPassword));
                    userRepo.save(user);
                })
            );
        };
    }
}