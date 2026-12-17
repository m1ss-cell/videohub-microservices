package com.videohub.user.controller;

import com.videohub.user.pojo.ChangePasswordRequest;
import com.videohub.user.pojo.Result;
import com.videohub.user.pojo.User;
import com.videohub.user.pojo.UserProfileDto;
import com.videohub.user.security.AuthContext;
import com.videohub.user.security.AuthUserDetails;
import com.videohub.user.service.CaptchaService;
import com.videohub.user.service.UserService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/user")
public class UserController {
    private static final Logger LOGGER = LoggerFactory.getLogger(UserController.class);
    private static final String CAPTCHA_UNAVAILABLE = "验证码服务暂不可用，请稍后重试";

    private final UserService userService;
    private final CaptchaService captchaService;
    private final SecurityContextRepository securityContextRepository;

    public UserController(
            UserService userService,
            CaptchaService captchaService,
            SecurityContextRepository securityContextRepository) {
        this.userService = userService;
        this.captchaService = captchaService;
        this.securityContextRepository = securityContextRepository;
    }

    @GetMapping("/captcha")
    public Result<CaptchaService.Challenge> captcha(HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        try {
            return Result.success(captchaService.create());
        } catch (DataAccessException e) {
            LOGGER.warn("Redis unavailable while issuing a CAPTCHA", e);
            return Result.error(CAPTCHA_UNAVAILABLE);
        }
    }

    @PostMapping("/register")
    public Result<Void> register(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String password) {
        String name = username == null ? "" : username.strip();
        if (name.isEmpty() || name.codePointCount(0, name.length()) > 20) {
            return Result.error("用户名须为 1–20 个字符");
        }
        int passwordLength = password == null ? 0 : password.codePointCount(0, password.length());
        if (passwordLength < 6 || passwordLength > 20 || password.isBlank()) {
            return Result.error("密码须为 6–20 个字符");
        }
        if (!userService.register(name, password)) {
            return Result.error("用户名已被占用");
        }
        return Result.success();
    }

    @PostMapping("/login")
    public Result<UserProfileDto> login(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String password,
            @RequestParam(required = false) String captchaId,
            @RequestParam(required = false) String captchaCode,
            HttpServletRequest request,
            HttpServletResponse response) {
        try {
            if (!captchaService.consume(captchaId, captchaCode)) {
                return Result.error("验证码错误或已失效，请输入新的验证码");
            }
        } catch (DataAccessException e) {
            LOGGER.warn("Redis unavailable while consuming a CAPTCHA", e);
            return Result.error(CAPTCHA_UNAVAILABLE);
        }
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            return Result.error("请输入用户名和密码");
        }
        User loginUser = userService.findByUserName(username);
        if (loginUser == null) {
            return Result.error("用户名不存在");
        }
        if (loginUser.getStatus() != null && loginUser.getStatus() == 1) {
            return Result.error("该账号已被冻结，请联系管理员");
        }
        if (!userService.verifyPassword(loginUser, password)) {
            return Result.error("密码错误");
        }

        // Prevent session fixation: invalidate any previous session before establishing the new authenticated session.
        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) {
            oldSession.invalidate();
        }

        AuthUserDetails principal = AuthUserDetails.fromUser(loginUser);
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        HttpSession newSession = request.getSession(true);
        newSession.setAttribute(FindByIndexNameSessionRepository.PRINCIPAL_NAME_INDEX_NAME, loginUser.getUsername());

        return Result.success(userService.getByUserId(loginUser.getUserId()));
    }

    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        Cookie cookie = new Cookie("VIDEOHUB_SESSION", "");
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
        return Result.success();
    }

    @GetMapping("/me")
    public Result<UserProfileDto> me() {
        AuthUserDetails current = AuthContext.requireCurrentUser();
        return Result.success(userService.getByUserId(current.getUserId()));
    }

    @GetMapping("/userInfo")
    public Result<UserProfileDto> userInfo(@RequestParam(required = false) String username) {
        return Result.success(userService.findProfileByUserName(username));
    }

    @GetMapping("/getByUserId")
    public Result<UserProfileDto> getByUserId(@RequestParam Integer userId) {
        return Result.success(userService.getByUserId(userId));
    }

    @PutMapping("/update")
    public Result<Void> update(@RequestBody @Validated User user) {
        AuthUserDetails current = AuthContext.requireCurrentUser();
        user.setUsername(current.getUsername());
        user.setUserId(current.getUserId());
        userService.update(user);
        return Result.success();
    }

    @PatchMapping("/updateAvatar")
    public Result<Void> updateAvatar(
            @RequestParam String avatar,
            @RequestParam(required = false) String username) {
        AuthUserDetails current = AuthContext.requireCurrentUser();
        userService.updateAvatar(avatar, current.getUsername());
        return Result.success();
    }

    @PatchMapping("/changePassword")
    public Result<Void> changePassword(@RequestBody(required = false) ChangePasswordRequest request) {
        if (request == null) {
            return Result.error("请求参数不能为空");
        }
        AuthUserDetails current = AuthContext.requireCurrentUser();
        String err = userService.changePassword(
                current.getUsername(),
                request.getOldPassword(),
                request.getNewPassword()
        );
        if (err != null) {
            return Result.error(err);
        }
        return Result.success();
    }

    @PatchMapping("/resetPwd")
    public Result<Map<String, Object>> resetPwd(@RequestBody(required = false) Map<String, String> payload) {
        String username = payload == null ? null : payload.get("username");
        String customPassword = payload == null ? null : payload.get("password");
        try {
            String temporaryPassword = userService.adminResetPwd(username, customPassword);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("username", username);
            data.put("temporaryPassword", temporaryPassword);
            data.put("mustResetPassword", true);
            return Result.success(data);
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/frozenUser")
    public Result<Void> frozenUser(@RequestParam Integer userId) {
        userService.frozenUser(userId);
        return Result.success();
    }

    @PostMapping("/thawUser")
    public Result<Void> thawUser(@RequestParam Integer userId) {
        userService.thawUser(userId);
        return Result.success();
    }

    @GetMapping("/getAllUser")
    public Result<List<UserProfileDto>> getAllUser() {
        return Result.success(userService.getAllUser());
    }

    @PostMapping("/addPermissions")
    public Result<Void> addPermissions(
            @RequestParam Integer userId,
            @RequestParam Integer permission) {
        userService.addPermissions(userId, permission);
        return Result.success();
    }

    @DeleteMapping("/deletePermissions")
    public Result<Void> deletePermissions(
            @RequestParam Integer userId,
            @RequestParam Integer permission) {
        userService.deletePermissions(userId, permission);
        return Result.success();
    }
}
