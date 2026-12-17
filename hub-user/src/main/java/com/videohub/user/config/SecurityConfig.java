package com.videohub.user.config;

import com.videohub.user.pojo.Result;
import com.videohub.user.security.CsrfCookieFilter;
import com.videohub.user.security.FrozenUserCheckFilter;
import com.videohub.user.security.InternalServiceTokenFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final FrozenUserCheckFilter frozenUserCheckFilter;
    private final InternalServiceTokenFilter internalServiceTokenFilter;
    private final ObjectMapper objectMapper;

    public SecurityConfig(
            FrozenUserCheckFilter frozenUserCheckFilter,
            InternalServiceTokenFilter internalServiceTokenFilter,
            ObjectMapper objectMapper) {
        this.frozenUserCheckFilter = frozenUserCheckFilter;
        this.internalServiceTokenFilter = internalServiceTokenFilter;
        this.objectMapper = objectMapper;
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            SecurityContextRepository securityContextRepository) throws Exception {
        CookieCsrfTokenRepository csrfTokenRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfTokenRepository.setCookiePath("/");

        CsrfTokenRequestAttributeHandler csrfRequestHandler = new CsrfTokenRequestAttributeHandler();
        csrfRequestHandler.setCsrfRequestAttributeName(null);

        http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfTokenRepository)
                        .csrfTokenRequestHandler(csrfRequestHandler)
                        .ignoringRequestMatchers("/internal/**", "/actuator/**")
                )
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .securityContext(sc -> sc.securityContextRepository(securityContextRepository))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authException) -> {
                            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            res.setCharacterEncoding(StandardCharsets.UTF_8.name());
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write(objectMapper.writeValueAsString(
                                    Result.error("未登录或会话已过期，请重新登录")));
                        })
                        .accessDeniedHandler((req, res, accessDeniedException) -> {
                            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            res.setCharacterEncoding(StandardCharsets.UTF_8.name());
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            String msg = accessDeniedException.getMessage();
                            if (msg == null || msg.isBlank() || "Access Denied".equals(msg)) {
                                msg = "无权限执行此操作";
                            }
                            res.getWriter().write(objectMapper.writeValueAsString(Result.error(msg)));
                        })
                )
                .authorizeHttpRequests(auth -> auth
                        // 1. Public endpoints
                        .requestMatchers(HttpMethod.GET, "/user/captcha", "/user/getByUserId", "/user/userInfo").permitAll()
                        .requestMatchers(HttpMethod.POST, "/user/register", "/user/login", "/user/logout").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/prometheus").permitAll()
                        // 2. Internal service-to-service endpoints (guarded by InternalServiceTokenFilter)
                        .requestMatchers("/internal/**").permitAll()
                        // 3. Admin-only endpoints (roleId = 4 -> ROLE_ADMIN)
                        .requestMatchers(
                                "/user/frozenUser",
                                "/user/thawUser",
                                "/user/getAllUser",
                                "/user/addPermissions",
                                "/user/deletePermissions",
                                "/user/resetPwd",
                                "/permission/setPermission"
                        ).hasRole("ADMIN")
                        // 4. All other endpoints require an authenticated session
                        .anyRequest().authenticated()
                )
                .addFilterBefore(internalServiceTokenFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(frozenUserCheckFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(new CsrfCookieFilter(), BasicAuthenticationFilter.class);

        return http.build();
    }
}
