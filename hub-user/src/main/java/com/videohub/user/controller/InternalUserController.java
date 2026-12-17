package com.videohub.user.controller;

import com.videohub.user.pojo.InternalContracts.BatchUserQueryRequest;
import com.videohub.user.pojo.InternalContracts.PublicUserSummary;
import com.videohub.user.pojo.InternalContracts.TokenExchangeRequest;
import com.videohub.user.pojo.InternalContracts.TokenExchangeResponse;
import com.videohub.user.pojo.Result;
import com.videohub.user.security.AuthContext;
import com.videohub.user.security.AuthUserDetails;
import com.videohub.user.security.TokenExchangeService;
import com.videohub.user.service.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Internal endpoints consumed by hub-gateway and peer microservices (never exposed externally).
 */
@RestController
@RequestMapping("/internal")
public class InternalUserController {

    private final TokenExchangeService tokenExchangeService;
    private final UserService userService;

    public InternalUserController(TokenExchangeService tokenExchangeService, UserService userService) {
        this.tokenExchangeService = tokenExchangeService;
        this.userService = userService;
    }

    @PostMapping("/auth/exchange")
    public Result<TokenExchangeResponse> exchangeToken(
            @RequestBody(required = false) TokenExchangeRequest request) {
        String audience = request == null ? null : request.audience();
        String sessionId = request == null ? null : request.sessionId();
        AuthUserDetails current = AuthContext.currentUserOrNull();
        TokenExchangeResponse response = tokenExchangeService.exchange(audience, current, sessionId);
        return Result.success(response);
    }

    @GetMapping("/auth/jwks")
    public Map<String, Object> jwks() {
        return tokenExchangeService.publicJwkSet();
    }

    @PostMapping("/users/batch")
    public Result<List<PublicUserSummary>> batchUsers(
            @RequestBody(required = false) BatchUserQueryRequest request) {
        List<Integer> userIds = request == null ? List.of() : request.userIds();
        return Result.success(userService.findPublicSummariesByUserIds(userIds));
    }
}
