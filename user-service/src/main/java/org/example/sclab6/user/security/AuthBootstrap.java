package org.example.sclab6.user.security;

import org.example.sclab6.user.entity.UserEntity;
import org.example.sclab6.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AuthBootstrap implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordService passwordService;
    private final String adminPassword;
    private final String auditorPassword;

    public AuthBootstrap(
            UserRepository userRepository,
            PasswordService passwordService,
            @Value("${app.bootstrap.admin-password:AdminPass123!}") String adminPassword,
            @Value("${app.bootstrap.auditor-password:AuditorPass123!}") String auditorPassword
    ) {
        this.userRepository = userRepository;
        this.passwordService = passwordService;
        this.adminPassword = adminPassword;
        this.auditorPassword = auditorPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        seedIfMissing("admin", "System Admin", adminPassword, "admin");
        seedIfMissing("auditor", "System Auditor", auditorPassword, "auditor");
    }

    private void seedIfMissing(String username, String name, String rawPassword, String role) {
        if (!userRepository.existsByUsername(username)) {
            userRepository.save(new UserEntity(
                    name,
                    username,
                    passwordService.hashPassword(rawPassword),
                    role
            ));
        }
    }
}
