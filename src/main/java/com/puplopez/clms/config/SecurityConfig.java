package com.puplopez.clms.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import com.puplopez.clms.model.User;
import com.puplopez.clms.repository.UserRepository;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public UserDetailsService userDetailsService(UserRepository userRepo) {
        return username -> {
            User user = userRepo.findByUsername(username.trim().toLowerCase())
                    .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

            boolean isApproved = user.getStatus() == null || "APPROVED".equalsIgnoreCase(user.getStatus());

            String normalizedRole = (user.getRole() != null && !user.getRole().isBlank())
                    ? user.getRole().trim().toUpperCase().replace("ROLE_", "")
                    : "PROFESSOR";

            if ("ict_admin".equalsIgnoreCase(user.getUsername())) {
                normalizedRole = "COORDINATOR";
            }

            return org.springframework.security.core.userdetails.User
                    .withUsername(user.getUsername())
                    .password(user.getPassword())
                    .roles(normalizedRole)
                    .disabled(!isApproved)
                    .build();
        };
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/request-account", "/css/**", "/js/**", "/images/**", "/error").permitAll()
                .requestMatchers("/coordinator/**").hasRole("COORDINATOR")
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .defaultSuccessUrl("/dashboard", true)
                .failureHandler((request, response, exception) -> {
                    if (exception instanceof DisabledException) {
                        response.sendRedirect("/login?pending=true");
                    } else {
                        response.sendRedirect("/login?error=true");
                    }
                })
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout=true")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .permitAll()
            );

        return http.build();
    }

    @Bean
    public CommandLineRunner seedDefaultAdmin(UserRepository userRepo, PasswordEncoder passwordEncoder) {
        return args -> {
            userRepo.findByUsername("ict_admin").ifPresentOrElse(existing -> {
                boolean changed = false;
                if (existing.getStatus() == null || !"APPROVED".equalsIgnoreCase(existing.getStatus())) {
                    existing.setStatus("APPROVED");
                    changed = true;
                }
                if (existing.getRole() == null || !"COORDINATOR".equalsIgnoreCase(existing.getRole())) {
                    existing.setRole("COORDINATOR");
                    changed = true;
                }
                if (changed) {
                    userRepo.save(existing);
                }
            }, () -> {
                User admin = new User();
                admin.setFullName("ICT Coordinator");
                admin.setUsername("ict_admin");
                admin.setPassword(passwordEncoder.encode("admin123"));
                admin.setRole("COORDINATOR");
                admin.setStatus("APPROVED");
                userRepo.save(admin);
            });
        };
    }
}