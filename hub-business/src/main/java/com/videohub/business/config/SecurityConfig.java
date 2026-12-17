package com.videohub.business.config;

import com.videohub.business.pojo.Result;
import com.videohub.business.security.BusinessPrincipal;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.client.RestTemplate;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
    public static final String INTERNAL_TOKEN_HEADER = "X-Internal-Token";

    private final ObjectMapper objectMapper;

    public SecurityConfig(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Bean
    @ConditionalOnMissingBean(JwtDecoder.class)
    public JwtDecoder jwtDecoder(
            @Value("${videohub.token.jwk-set-uri:http://127.0.0.1:8081/internal/auth/jwks}") String jwkSetUri,
            @Value("${videohub.internal.shared-secret}") String internalSecret,
            @Value("${videohub.token.expected-audience:hub-business}") String expectedAudience) {
        RestTemplate restTemplate = new RestTemplate();
        restTemplate.setInterceptors(List.of((request, body, execution) -> {
            request.getHeaders().set(INTERNAL_TOKEN_HEADER, internalSecret);
            return execution.execute(request, body);
        }));
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri)
                .restOperations(restTemplate)
                .build();
        decoder.setJwtValidator(createAudienceValidator(expectedAudience));
        return decoder;
    }

    public static OAuth2TokenValidator<Jwt> createAudienceValidator(String expectedAudience) {
        OAuth2TokenValidator<Jwt> defaultValidator = JwtValidators.createDefault();
        OAuth2TokenValidator<Jwt> audienceValidator = jwt -> {
            if (jwt.getAudience() != null && jwt.getAudience().contains(expectedAudience)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "JWT audience does not match " + expectedAudience, null));
        };
        return new DelegatingOAuth2TokenValidator<>(defaultValidator, audienceValidator);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authException) -> {
                            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            res.setCharacterEncoding(StandardCharsets.UTF_8.name());
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.getWriter().write(objectMapper.writeValueAsString(
                                    Result.error("未登录或访问令牌已失效，请重新登录")));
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
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(this::convertJwt))
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET,
                                "/adSlotOrder/plans",
                                "/advertisement/getAdvertisementInfo",
                                "/advertisement/getRandomAdvertisement",
                                "/advertisement/getRandomAdvertisements",
                                "/actuator/health",
                                "/actuator/prometheus"
                        ).permitAll()
                        .requestMatchers(HttpMethod.POST,
                                "/advertisement/impression",
                                "/advertisement/click",
                                "/advertisement/addViewCount",
                                "/advertisement/addCompletionCount"
                        ).permitAll()
                        .requestMatchers(
                                "/adSlot/addAdSlot",
                                "/adSlot/updateAdSlot",
                                "/advertisement/pending",
                                "/advertisement/review"
                        ).hasRole("ADMIN")
                        .requestMatchers(
                                "/adSlot/getUsable",
                                "/adSlot/useAdSlot",
                                "/adSlotOrder/createOrder",
                                "/adSlotOrder/confirmPayment",
                                "/adSlotOrder/getUsableAdSlot",
                                "/adSlotOrder/myOrders",
                                "/adSlotOrder/useAdSlot",
                                "/advertisement/uploadAdvertisement",
                                "/advertisement/status",
                                "/advertisement/getAdvertisementByUserId",
                                "/advertisement/analytics"
                        ).hasAnyRole("ADVERTISER", "ADMIN")
                        .anyRequest().authenticated()
                );

        return http.build();
    }

    private AbstractAuthenticationToken convertJwt(Jwt jwt) {
        BusinessPrincipal p = BusinessPrincipal.fromJwt(jwt);
        return new UsernamePasswordAuthenticationToken(p, jwt, p.toAuthorities());
    }

    @Bean
    public NewTopic cooperationChangedTopic(
            @Value("${videohub.kafka.topics.cooperation-changed:videohub.business.cooperation.changed}") String name) {
        return TopicBuilder.name(name).partitions(1).replicas(1).build();
    }
}
