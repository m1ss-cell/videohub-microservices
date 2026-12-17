package com.videohub.user;

import com.videohub.user.security.InternalServiceTokenFilter;
import com.videohub.user.security.TokenExchangeService;
import com.videohub.user.service.CaptchaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "spring.config.additional-location=optional:file:${user.home}/.videohub/cloud/services/hub-user.properties",
        "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.nacos.discovery.register-enabled=false"
})
class HubUserIntegrationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TokenExchangeService tokenExchangeService;

    @Value("${videohub.internal.shared-secret}")
    private String internalSecret;

    private String url(String path) {
        return "http://127.0.0.1:" + port + path;
    }

    private static final class BrowserSession {
        final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        final HttpClient client = HttpClient.newBuilder().cookieHandler(cookies).build();

        String xsrfToken() {
            for (HttpCookie cookie : cookies.getCookieStore().getCookies()) {
                if ("XSRF-TOKEN".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
            return null;
        }

        HttpCookie sessionCookie() {
            for (HttpCookie cookie : cookies.getCookieStore().getCookies()) {
                if ("VIDEOHUB_SESSION".equals(cookie.getName())) {
                    return cookie;
                }
            }
            return null;
        }
    }

    private HttpResponse<String> get(BrowserSession session, String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url(path))).GET().build();
        return session.client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> send(
            BrowserSession session,
            String method,
            String path,
            String contentType,
            String body,
            boolean includeCsrf,
            Map<String, String> extraHeaders) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(url(path)));
        if (contentType != null) {
            builder.header("Content-Type", contentType);
        }
        if (includeCsrf && session.xsrfToken() != null) {
            builder.header("X-XSRF-TOKEN", session.xsrfToken());
        }
        if (extraHeaders != null) {
            extraHeaders.forEach(builder::header);
        }
        HttpRequest.BodyPublisher publisher = body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8);
        builder.method(method, publisher);
        return session.client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String loginWithRealCaptcha(BrowserSession session, String username, String password) throws Exception {
        HttpResponse<String> capRes = get(session, "/user/captcha");
        assertThat(capRes.statusCode()).isEqualTo(200);
        assertThat(capRes.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
        assertThat(session.xsrfToken()).isNotBlank();

        JsonNode capJson = objectMapper.readTree(capRes.body());
        String captchaId = capJson.path("data").path("captchaId").asString();
        String answer = stringRedisTemplate.opsForValue().get("videohub:captcha:" + captchaId);
        assertThat(answer).isNotBlank();

        String form = "username=" + enc(username)
                + "&password=" + enc(password)
                + "&captchaId=" + enc(captchaId)
                + "&captchaCode=" + enc(answer);
        HttpResponse<String> loginRes = send(
                session, "POST", "/user/login", "application/x-www-form-urlencoded", form, true, null);
        assertThat(loginRes.statusCode()).isEqualTo(200);
        return loginRes.body();
    }

    private static String enc(String v) {
        return URLEncoder.encode(v, StandardCharsets.UTF_8);
    }

    @Test
    void csrfProtectionAndPublicProtectedAdminBoundariesWork() throws Exception {
        BrowserSession anon = new BrowserSession();

        // Public endpoints succeed anonymously
        HttpResponse<String> pub = get(anon, "/user/getByUserId?userId=2");
        assertThat(pub.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(pub.body()).path("data").path("username").asString()).isEqualTo("12345670000");
        assertThat(anon.xsrfToken()).isNotBlank();

        // Protected endpoints return 401 when unauthenticated
        assertThat(get(anon, "/user/me").statusCode()).isEqualTo(401);
        assertThat(get(anon, "/user/getAllUser").statusCode()).isEqualTo(401);

        // Mutating request without CSRF header is rejected with 403
        HttpResponse<String> noCsrf = send(
                anon, "POST", "/user/register", "application/x-www-form-urlencoded",
                "username=nocsrfuser&password=Password123", false, null);
        assertThat(noCsrf.statusCode()).isEqualTo(403);

        // Internal endpoints reject missing/wrong X-Internal-Token
        HttpResponse<String> badInternal = send(
                anon, "POST", "/internal/users/batch", "application/json",
                "{\"userIds\":[2,3]}", false, Map.of(InternalServiceTokenFilter.INTERNAL_TOKEN_HEADER, "wrong-secret"));
        assertThat(badInternal.statusCode()).isEqualTo(401);

        // Internal batch query succeeds with valid X-Internal-Token and never leaks password
        HttpResponse<String> batchRes = send(
                anon, "POST", "/internal/users/batch", "application/json",
                "{\"userIds\":[2,3,4]}", false, Map.of(InternalServiceTokenFilter.INTERNAL_TOKEN_HEADER, internalSecret));
        assertThat(batchRes.statusCode()).isEqualTo(200);
        JsonNode batchJson = objectMapper.readTree(batchRes.body());
        assertThat(batchJson.path("code").asInt()).isEqualTo(0);
        assertThat(batchJson.path("data").size()).isEqualTo(3);
        assertThat(batchRes.body()).doesNotContain("$argon2id$");

        // Internal JWKS returns RSA public key set
        HttpResponse<String> jwksRes = send(
                anon, "GET", "/internal/auth/jwks", null, null, false,
                Map.of(InternalServiceTokenFilter.INTERNAL_TOKEN_HEADER, internalSecret));
        assertThat(jwksRes.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(jwksRes.body()).path("keys").size()).isGreaterThan(0);
    }

    @Test
    void fullAccountLifecycleMultiDeviceFreezeAndHdPermissionRevocationWork() throws Exception {
        String testUser = "ut_" + (System.currentTimeMillis() % 1_000_000_000L);
        String initialPwd = "InitPass123";
        String updatedPwd = "NewPass456";
        Integer createdUserId = null;

        try {
            BrowserSession regBrowser = new BrowserSession();
            // Obtain CSRF cookie first
            assertThat(get(regBrowser, "/user/captcha").statusCode()).isEqualTo(200);

            // Register new user
            HttpResponse<String> regRes = send(
                    regBrowser, "POST", "/user/register", "application/x-www-form-urlencoded",
                    "username=" + enc(testUser) + "&password=" + enc(initialPwd), true, null);
            assertThat(regRes.statusCode()).isEqualTo(200);
            assertThat(objectMapper.readTree(regRes.body()).path("code").asInt()).isEqualTo(0);

            // Duplicate registration (different case) rejected
            HttpResponse<String> dupRes = send(
                    regBrowser, "POST", "/user/register", "application/x-www-form-urlencoded",
                    "username=" + enc(testUser.toUpperCase()) + "&password=" + enc(initialPwd), true, null);
            assertThat(objectMapper.readTree(dupRes.body()).path("code").asInt()).isEqualTo(1);

            // Two independent devices log in as the same user
            BrowserSession deviceA = new BrowserSession();
            JsonNode loginA = objectMapper.readTree(loginWithRealCaptcha(deviceA, testUser, initialPwd));
            assertThat(loginA.path("code").asInt()).isEqualTo(0);
            createdUserId = loginA.path("data").path("userId").asInt();
            assertThat(deviceA.sessionCookie()).isNotNull();
            assertThat(deviceA.sessionCookie().isHttpOnly()).isTrue();

            BrowserSession deviceB = new BrowserSession();
            JsonNode loginB = objectMapper.readTree(loginWithRealCaptcha(deviceB, testUser, initialPwd));
            assertThat(loginB.path("code").asInt()).isEqualTo(0);

            // Both devices can access /user/me
            assertThat(get(deviceA, "/user/me").statusCode()).isEqualTo(200);
            assertThat(get(deviceB, "/user/me").statusCode()).isEqualTo(200);

            // Normal user cannot access admin endpoints
            assertThat(get(deviceA, "/user/getAllUser").statusCode()).isEqualTo(403);

            // Update nickname & avatar validation
            HttpResponse<String> updateRes = send(
                    deviceA, "PUT", "/user/update", "application/json",
                    "{\"nickname\":\"测试昵称\"}", true, null);
            assertThat(updateRes.statusCode()).isEqualTo(200);
            assertThat(objectMapper.readTree(get(deviceA, "/user/me").body()).path("data").path("nickname").asString())
                    .isEqualTo("测试昵称");

            HttpResponse<String> badAvatar = send(
                    deviceA, "PATCH", "/user/updateAvatar?avatar=" + enc("javascript:alert(1)"),
                    null, null, true, null);
            assertThat(badAvatar.statusCode()).isEqualTo(400);

            HttpResponse<String> goodAvatar = send(
                    deviceA, "PATCH", "/user/updateAvatar?avatar=" + enc("/media/avatar-ok.png"),
                    null, null, true, null);
            assertThat(goodAvatar.statusCode()).isEqualTo(200);

            // Change password
            HttpResponse<String> chPwdRes = send(
                    deviceA, "PATCH", "/user/changePassword", "application/json",
                    "{\"oldPassword\":\"" + initialPwd + "\",\"newPassword\":\"" + updatedPwd + "\"}",
                    true, null);
            assertThat(chPwdRes.statusCode()).isEqualTo(200);
            assertThat(objectMapper.readTree(chPwdRes.body()).path("code").asInt()).isEqualTo(0);

            // Prepare an admin account (user 5) by logging in via admin session
            // Create temporary admin password or use a dedicated temp admin user? Let's elevate a temp admin cleanly!
            String tempAdmin = "adm_" + (System.currentTimeMillis() % 1_000_000_000L);
            String tempAdminPwd = "AdminPass123";
            try {
                HttpResponse<String> regAdmin = send(
                        regBrowser, "POST", "/user/register", "application/x-www-form-urlencoded",
                        "username=" + enc(tempAdmin) + "&password=" + enc(tempAdminPwd), true, null);
                assertThat(objectMapper.readTree(regAdmin.body()).path("code").asInt()).isEqualTo(0);
                jdbcTemplate.update("UPDATE app_user SET role_id = 4 WHERE username = ?", tempAdmin);

                BrowserSession admin = new BrowserSession();
                JsonNode adminLogin = objectMapper.readTree(loginWithRealCaptcha(admin, tempAdmin, tempAdminPwd));
                assertThat(adminLogin.path("code").asInt()).isEqualTo(0);

                // Grant HD permission (1) via /user/addPermissions and verify token exchange includes permission 1
                HttpResponse<String> addPerm = send(
                        admin, "POST", "/user/addPermissions?userId=" + createdUserId + "&permission=1",
                        null, null, true, null);
                assertThat(addPerm.statusCode()).isEqualTo(200);

                HttpResponse<String> ex1 = send(
                        deviceA, "POST", "/internal/auth/exchange", "application/json",
                        "{\"audience\":\"hub-video\"}", false,
                        Map.of(InternalServiceTokenFilter.INTERNAL_TOKEN_HEADER, internalSecret));
                assertThat(ex1.statusCode()).isEqualTo(200);
                String jwt1 = objectMapper.readTree(ex1.body()).path("data").path("token").asString();
                Jwt decoded1 = tokenExchangeService.decodeForVerification(jwt1);
                assertThat(decoded1.getAudience()).containsExactly("hub-video");
                List<Integer> perms1 = decoded1.<List<Number>>getClaim("permissions").stream()
                        .map(Number::intValue).toList();
                assertThat(perms1).contains(1);

                // Acceptance criterion: Revoke HD permission -> newly minted token no longer carries HD permission
                HttpResponse<String> delPerm = send(
                        admin, "DELETE", "/user/deletePermissions?userId=" + createdUserId + "&permission=1",
                        null, null, true, null);
                assertThat(delPerm.statusCode()).isEqualTo(200);

                HttpResponse<String> ex2 = send(
                        deviceA, "POST", "/internal/auth/exchange", "application/json",
                        "{\"audience\":\"hub-video\"}", false,
                        Map.of(InternalServiceTokenFilter.INTERNAL_TOKEN_HEADER, internalSecret));
                assertThat(ex2.statusCode()).isEqualTo(200);
                String jwt2 = objectMapper.readTree(ex2.body()).path("data").path("token").asString();
                Jwt decoded2 = tokenExchangeService.decodeForVerification(jwt2);
                List<Integer> perms2 = decoded2.<List<Number>>getClaim("permissions").stream()
                        .map(Number::intValue).toList();
                assertThat(perms2).doesNotContain(1);

                // Legacy compatibility endpoint /permission/setPermission works for admin
                HttpResponse<String> legacyPerm = send(
                        admin, "POST", "/permission/setPermission?userId=" + createdUserId + "&permissionId=3",
                        null, null, true, null);
                assertThat(legacyPerm.statusCode()).isEqualTo(200);

                // Acceptance criterion: Freeze account -> BOTH Device A and Device B fail on next protected request
                HttpResponse<String> freezeRes = send(
                        admin, "POST", "/user/frozenUser?userId=" + createdUserId,
                        null, null, true, null);
                assertThat(freezeRes.statusCode()).isEqualTo(200);

                assertThat(get(deviceA, "/user/me").statusCode()).isIn(401, 403);
                assertThat(get(deviceB, "/user/me").statusCode()).isIn(401, 403);

                // Frozen user cannot log in again
                BrowserSession deviceC = new BrowserSession();
                JsonNode frozenLogin = objectMapper.readTree(loginWithRealCaptcha(deviceC, testUser, updatedPwd));
                assertThat(frozenLogin.path("code").asInt()).isEqualTo(1);
                assertThat(frozenLogin.path("message").asString()).contains("冻结");

                // Thaw user -> old sessions A & B stay invalid, new login succeeds
                HttpResponse<String> thawRes = send(
                        admin, "POST", "/user/thawUser?userId=" + createdUserId,
                        null, null, true, null);
                assertThat(thawRes.statusCode()).isEqualTo(200);
                assertThat(get(deviceA, "/user/me").statusCode()).isEqualTo(401);
                assertThat(get(deviceB, "/user/me").statusCode()).isEqualTo(401);

                BrowserSession deviceD = new BrowserSession();
                JsonNode loginD = objectMapper.readTree(loginWithRealCaptcha(deviceD, testUser, updatedPwd));
                assertThat(loginD.path("code").asInt()).isEqualTo(0);

                // Admin resetPwd revokes active session and sets mustResetPassword=true
                HttpResponse<String> resetRes = send(
                        admin, "PATCH", "/user/resetPwd", "application/json",
                        "{\"username\":\"" + testUser + "\"}", true, null);
                assertThat(resetRes.statusCode()).isEqualTo(200);
                JsonNode resetJson = objectMapper.readTree(resetRes.body());
                assertThat(resetJson.path("code").asInt()).isEqualTo(0);
                assertThat(resetJson.path("data").path("mustResetPassword").asBoolean()).isTrue();
                assertThat(resetJson.path("data").path("temporaryPassword").asString()).hasSize(12);
                assertThat(get(deviceD, "/user/me").statusCode()).isEqualTo(401);
            } finally {
                jdbcTemplate.update("DELETE FROM app_user WHERE username = ?", tempAdmin);
            }
        } finally {
            if (createdUserId != null) {
                jdbcTemplate.update("DELETE FROM user_permission WHERE user_id = ?", createdUserId);
                jdbcTemplate.update("DELETE FROM app_user WHERE user_id = ?", createdUserId);
            }
        }
    }
}
