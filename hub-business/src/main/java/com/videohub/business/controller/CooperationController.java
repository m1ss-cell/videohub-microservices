package com.videohub.business.controller;

import com.videohub.business.pojo.BusinessModels.CooperationRequest;
import com.videohub.business.pojo.BusinessModels.CreatorPartnerDto;
import com.videohub.business.pojo.Result;
import com.videohub.business.security.BusinessPrincipal;
import com.videohub.business.service.CooperationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/cooperation")
public class CooperationController {

    private final CooperationService cooperationService;

    public CooperationController(CooperationService cooperationService) {
        this.cooperationService = cooperationService;
    }

    @GetMapping("/options")
    public Result<Map<String, Object>> getOptions() {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        return Result.success(cooperationService.getOptions(current.userId()));
    }

    @GetMapping("/creators")
    public Result<List<CreatorPartnerDto>> listCreators() {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        return Result.success(cooperationService.listCreators(current.userId()));
    }

    @PostMapping("/create")
    public Result<CooperationRequest> create(@RequestBody CooperationRequest request) {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        return cooperationService.createRequest(current.userId(), request);
    }

    @GetMapping("/my")
    public Result<Map<String, Object>> getMyRequests() {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        return Result.success(cooperationService.getMyRequests(current.userId()));
    }

    @PutMapping("/{requestId}/status")
    public Result<CooperationRequest> updateStatus(
            @PathVariable Integer requestId,
            @RequestBody(required = false) Map<String, String> body) {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        String status = body == null ? null : body.get("status");
        String replyNote = body == null ? null : body.get("replyNote");
        return cooperationService.updateStatus(current.userId(), current.isAdmin(), requestId, status, replyNote);
    }
}
