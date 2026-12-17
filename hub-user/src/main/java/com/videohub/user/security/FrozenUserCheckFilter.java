package com.videohub.user.security;

import com.videohub.user.mapper.UserMapper;
import com.videohub.user.pojo.Result;
import com.videohub.user.pojo.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Ensures frozen accounts are immediately rejected even if a session existed prior to freezing.
 */
@Component
public class FrozenUserCheckFilter extends OncePerRequestFilter {

    private final UserMapper userMapper;
    private final ObjectMapper objectMapper;

    public FrozenUserCheckFilter(UserMapper userMapper, ObjectMapper objectMapper) {
        this.userMapper = userMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        AuthUserDetails current = AuthContext.currentUserOrNull();
        if (current != null && current.getUserId() != null) {
            User dbUser = userMapper.getByUserId(current.getUserId());
            if (dbUser == null || (dbUser.getStatus() != null && dbUser.getStatus() == 1)) {
                SecurityContextHolder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null) {
                    session.invalidate();
                }
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.getWriter().write(objectMapper.writeValueAsString(
                        Result.error("该账号已被冻结，无法继续操作")));
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}
