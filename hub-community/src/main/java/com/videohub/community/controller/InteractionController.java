package com.videohub.community.controller;

import com.videohub.community.pojo.CommunityContracts.InteractionRequest;
import com.videohub.community.pojo.Result;
import com.videohub.community.security.CommunityAuthContext;
import com.videohub.community.security.CommunityPrincipal;
import com.videohub.community.service.InteractionService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class InteractionController {

    private final InteractionService interactionService;

    public InteractionController(InteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @GetMapping("/analytics/video/interaction/status")
    public Result<Map<String, Object>> getInteractionStatus(
            @RequestParam Integer videoId,
            @RequestParam(required = false) Integer userId) {
        CommunityPrincipal current = CommunityAuthContext.currentUserOrNull();
        Integer effectiveUserId = current != null ? current.userId() : null;
        return Result.success(interactionService.getInteractionStatus(videoId, effectiveUserId));
    }

    @PostMapping("/analytics/video/interaction")
    public Result<Map<String, Object>> toggleInteraction(@RequestBody InteractionRequest request) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        if (request == null) {
            return Result.error("参数不完整");
        }
        request.setUserId(current.userId());
        return Result.success(interactionService.toggleInteraction(request));
    }

    @PostMapping("/analytics/video/follow")
    public Result<Void> recordFollowFromVideo(@RequestParam Integer videoId) {
        CommunityAuthContext.requireCurrentUser();
        // Legacy compatibility endpoint: follow attribution is carried on /follow/setFollow?videoId=...
        // so this endpoint no longer double-counts independently.
        return Result.success();
    }

    @PutMapping("/videos/{id}/likes")
    public Result<Map<String, Object>> putLike(@PathVariable("id") Integer videoId) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        return Result.success(interactionService.setLike(videoId, current.userId()));
    }

    @DeleteMapping("/videos/{id}/likes")
    public Result<Map<String, Object>> deleteLike(@PathVariable("id") Integer videoId) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        return Result.success(interactionService.removeLike(videoId, current.userId()));
    }

    @PutMapping("/videos/{id}/favorites")
    public Result<Map<String, Object>> putFavorite(@PathVariable("id") Integer videoId) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        return Result.success(interactionService.setFavorite(videoId, current.userId()));
    }

    @DeleteMapping("/videos/{id}/favorites")
    public Result<Map<String, Object>> deleteFavorite(@PathVariable("id") Integer videoId) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        return Result.success(interactionService.removeFavorite(videoId, current.userId()));
    }
}
