package com.videohub.user.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * Revokes all active Redis sessions for a principal (used when freezing an account or resetting password).
 */
@Service
public class SessionRevocationService {
    private static final Logger LOGGER = LoggerFactory.getLogger(SessionRevocationService.class);

    private final ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> sessionRepositoryProvider;

    public SessionRevocationService(
            ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> sessionRepositoryProvider) {
        this.sessionRepositoryProvider = sessionRepositoryProvider;
    }

    public int revokeSessionsForUser(String username) {
        if (username == null || username.isBlank()) {
            return 0;
        }
        FindByIndexNameSessionRepository<? extends Session> repo = sessionRepositoryProvider.getIfAvailable();
        if (repo == null) {
            LOGGER.warn("Session repository unavailable; skipping active session revocation for {}", username);
            return 0;
        }
        Map<String, ? extends Session> sessions = repo.findByPrincipalName(username);
        if (sessions == null || sessions.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (String sessionId : sessions.keySet()) {
            repo.deleteById(sessionId);
            count++;
        }
        LOGGER.info("Revoked {} active Redis session(s) for user {}", count, username);
        return count;
    }
}
