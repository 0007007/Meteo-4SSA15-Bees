package com.meteo.user.health;

import com.meteo.user.repository.UserRepository;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class UsersHealthIndicator implements HealthIndicator {

    private final UserRepository userRepository;

    public UsersHealthIndicator(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public Health health() {
        try {
            long count = userRepository.count();
            return Health.up()
                    .withDetail("usersCount", count)
                    .withDetail("message", "La table des utilisateurs est accessible")
                    .build();
        } catch (Exception e) {
            return Health.down()
                    .withDetail("message", "Impossible de lire la table des utilisateurs")
                    .withDetail("error", e.getMessage())
                    .build();
        }
    }
}