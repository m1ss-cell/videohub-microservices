package com.videohub.user.component;

import com.videohub.user.mapper.UserMapper;
import com.videohub.user.pojo.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Migrates any legacy plaintext passwords in app_user to Argon2id hashes on startup
 * and marks migrated accounts as requiring a password reset.
 */
@Component
public class PasswordMigrationRunner implements ApplicationRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(PasswordMigrationRunner.class);
    private static final String ARGON2ID_PREFIX = "$argon2id$";

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public PasswordMigrationRunner(UserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<User> allUsers = userMapper.findAllUsersForMigration();
        int migrated = 0;
        for (User user : allUsers) {
            String stored = user.getPassword();
            if (stored != null && !stored.startsWith(ARGON2ID_PREFIX)) {
                String encoded = passwordEncoder.encode(stored);
                userMapper.updatePasswordByUserId(user.getUserId(), encoded, true);
                migrated++;
            }
        }
        if (migrated > 0) {
            LOGGER.info("Migrated {} legacy plaintext user password(s) to Argon2id and flagged must_reset_password=true.", migrated);
        }
    }
}
