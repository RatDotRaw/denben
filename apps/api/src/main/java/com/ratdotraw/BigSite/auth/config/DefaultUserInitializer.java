package com.ratdotraw.BigSite.auth.config;

import com.ratdotraw.BigSite.auth.entity.UserEntity;
import com.ratdotraw.BigSite.auth.repositories.UserRepository;
import org.apache.catalina.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;

@Component
public class DefaultUserInitializer implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DefaultUserInitializer.class);
    private static final String DEFAULT_USERNAME = "admin";
    private static final String DEFAULT_EMAIL = "admin@example.com";

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;

    public DefaultUserInitializer(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.findByUsername(DEFAULT_USERNAME).isPresent()) return;

        String password = generatePassword();
        UserEntity user = UserEntity.register(DEFAULT_USERNAME, DEFAULT_EMAIL, passwordEncoder.encode(password));
        userRepository.save(user);

        log.warn("Default user name: {}  email: {}  password: {}", DEFAULT_USERNAME, DEFAULT_EMAIL, password);
    }

    private static String generatePassword() {
        byte[] bytes = new byte[24];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
