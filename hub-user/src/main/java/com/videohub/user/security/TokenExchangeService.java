package com.videohub.user.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.videohub.user.mapper.PermissionMapper;
import com.videohub.user.mapper.UserMapper;
import com.videohub.user.pojo.InternalContracts.TokenExchangeResponse;
import com.videohub.user.pojo.User;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Service;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Validates active user sessions against current database state and mints
 * short-lived, audience-scoped RS256 JWTs for downstream microservices.
 */
@Service
public class TokenExchangeService {

    private final UserMapper userMapper;
    private final PermissionMapper permissionMapper;
    private final SessionRevocationService sessionRevocationService;
    private final ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> sessionRepositoryProvider;
    private final String issuer;
    private final Duration tokenTtl;
    private final Set<String> allowedAudiences;
    private final RSAKey rsaKey;
    private final JwtEncoder jwtEncoder;
    private final JwtDecoder jwtDecoder;

    public TokenExchangeService(
            UserMapper userMapper,
            PermissionMapper permissionMapper,
            SessionRevocationService sessionRevocationService,
            ObjectProvider<FindByIndexNameSessionRepository<? extends Session>> sessionRepositoryProvider,
            @Value("${videohub.token.issuer:hub-user}") String issuer,
            @Value("${videohub.token.ttl:60s}") Duration tokenTtl,
            @Value("${videohub.token.allowed-audiences:hub-user,hub-video,hub-community,hub-analytics,hub-business}") List<String> allowedAudiences) {
        this.userMapper = userMapper;
        this.permissionMapper = permissionMapper;
        this.sessionRevocationService = sessionRevocationService;
        this.sessionRepositoryProvider = sessionRepositoryProvider;
        this.issuer = issuer;
        this.tokenTtl = tokenTtl;
        this.allowedAudiences = Set.copyOf(allowedAudiences);
        this.rsaKey = generateRsaKey();
        this.jwtEncoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(this.rsaKey)));
        this.jwtDecoder = NimbusJwtDecoder.withPublicKey(getPublicKey(this.rsaKey)).build();
    }

    public TokenExchangeResponse exchange(String audience, AuthUserDetails currentPrincipal, String sessionId) {
        if (audience == null || audience.isBlank()) {
            throw new IllegalArgumentException("目标服务 audience 不能为空");
        }
        String normalizedAudience = audience.strip();
        if (!allowedAudiences.contains(normalizedAudience)) {
            throw new IllegalArgumentException("不支持的目标服务: " + normalizedAudience);
        }

        AuthUserDetails principal = currentPrincipal != null
                ? currentPrincipal
                : resolvePrincipalFromSessionId(sessionId);
        if (principal == null || principal.getUserId() == null) {
            throw new InsufficientAuthenticationException("未登录或会话已过期");
        }

        User dbUser = userMapper.getByUserId(principal.getUserId());
        if (dbUser == null || (dbUser.getStatus() != null && dbUser.getStatus() == 1)) {
            if (dbUser != null) {
                sessionRevocationService.revokeSessionsForUser(dbUser.getUsername());
            } else if (principal.getUsername() != null) {
                sessionRevocationService.revokeSessionsForUser(principal.getUsername());
            }
            throw new AccessDeniedException("该账号已被冻结，无法签发访问令牌");
        }

        List<Integer> permissions = permissionMapper.getPermissionByUserId(dbUser.getUserId());
        if (permissions == null) {
            permissions = List.of();
        }
        AuthUserDetails freshPrincipal = AuthUserDetails.fromUser(dbUser);
        List<String> roles = freshPrincipal.getRoleNames();

        Instant now = Instant.now();
        Instant expiresAt = now.plus(tokenTtl);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(String.valueOf(dbUser.getUserId()))
                .audience(List.of(normalizedAudience))
                .issuedAt(now)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString())
                .claim("uid", dbUser.getUserId())
                .claim("username", dbUser.getUsername())
                .claim("roleId", dbUser.getRoleId())
                .claim("roles", roles)
                .claim("permissions", permissions)
                .build();

        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256)
                .keyId(rsaKey.getKeyID())
                .build();

        Jwt jwt = jwtEncoder.encode(JwtEncoderParameters.from(header, claims));
        return new TokenExchangeResponse(
                jwt.getTokenValue(),
                expiresAt,
                normalizedAudience,
                dbUser.getUserId(),
                dbUser.getUsername(),
                dbUser.getRoleId(),
                roles,
                permissions
        );
    }

    public Map<String, Object> publicJwkSet() {
        return new JWKSet(rsaKey.toPublicJWK()).toJSONObject();
    }

    public Jwt decodeForVerification(String token) {
        return jwtDecoder.decode(token);
    }

    private AuthUserDetails resolvePrincipalFromSessionId(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return null;
        }
        FindByIndexNameSessionRepository<? extends Session> repo = sessionRepositoryProvider.getIfAvailable();
        if (repo == null) {
            return null;
        }
        Session session = repo.findById(sessionId.strip());
        if (session == null || session.isExpired()) {
            return null;
        }
        Object ctxObj = session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        if (ctxObj instanceof SecurityContext context) {
            Authentication auth = context.getAuthentication();
            if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof AuthUserDetails details) {
                return details;
            }
        }
        return null;
    }

    private static RSAKey generateRsaKey() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();
            return new RSAKey.Builder((RSAPublicKey) pair.getPublic())
                    .privateKey((RSAPrivateKey) pair.getPrivate())
                    .keyID("hub-user-" + UUID.randomUUID())
                    .build();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Failed to initialize RSA keypair for JWT signing", e);
        }
    }

    private static RSAPublicKey getPublicKey(RSAKey key) {
        try {
            return key.toRSAPublicKey();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to extract RSA public key", e);
        }
    }
}
