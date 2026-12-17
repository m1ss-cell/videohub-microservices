package com.videohub.business.controller;

import com.videohub.business.pojo.BusinessModels.Advertisement;
import com.videohub.business.pojo.Result;
import com.videohub.business.security.BusinessPrincipal;
import com.videohub.business.service.AdvertisementService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/advertisement")
public class AdvertisementController {

    private final AdvertisementService advertisementService;

    public AdvertisementController(AdvertisementService advertisementService) {
        this.advertisementService = advertisementService;
    }

    @PostMapping("/uploadAdvertisement")
    public Result<Advertisement> uploadAdvertisement(@RequestBody Advertisement advertisement) {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        try {
            return Result.success(advertisementService.uploadAdvertisement(advertisement, current.userId()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/pending")
    public Result<List<Advertisement>> getPending() {
        return Result.success(advertisementService.getPendingAds());
    }

    @PostMapping("/review")
    public Result<Advertisement> review(
            @RequestParam Integer advertisementId,
            @RequestParam boolean approved) {
        try {
            return Result.success(advertisementService.reviewAdvertisement(advertisementId, approved));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/status")
    public Result<Advertisement> updateStatus(@RequestBody(required = false) Map<String, Object> payload) {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        if (payload == null || payload.get("advertisementId") == null || payload.get("status") == null) {
            return Result.error("参数不完整");
        }
        Integer adId = Integer.valueOf(payload.get("advertisementId").toString());
        String status = payload.get("status").toString();
        try {
            return Result.success(advertisementService.updateStatus(adId, status, current.userId(), current.isAdmin()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/getAdvertisementInfo")
    public Result<Advertisement> getAdvertisementInfo(@RequestParam Integer advertisementId) {
        return Result.success(advertisementService.getAdvertisementInfo(advertisementId));
    }

    @GetMapping("/getAdvertisementByUserId")
    public Result<List<Advertisement>> getAdvertisementByUserId(@RequestParam(required = false) Integer userId) {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        if (userId != null && !userId.equals(current.userId()) && !current.isAdmin()) {
            throw new AccessDeniedException("无权限查看其他广告主的广告列表");
        }
        return Result.success(advertisementService.getAdsByUserId(userId != null ? userId : current.userId()));
    }

    @GetMapping("/getRandomAdvertisement")
    public Result<Advertisement> getRandomAdvertisement() {
        return Result.success(advertisementService.getRandomAdvertisement());
    }

    @GetMapping("/getRandomAdvertisements")
    public Result<List<Advertisement>> getRandomAdvertisements(@RequestParam(defaultValue = "3") Integer count) {
        return Result.success(advertisementService.getRandomAdvertisements(count));
    }

    @PostMapping("/impression")
    public Result<Void> recordImpression(@RequestBody(required = false) Map<String, Object> payload) {
        if (payload == null || payload.get("advertisementId") == null) {
            return Result.error("缺少 advertisementId");
        }
        Integer adId = Integer.valueOf(payload.get("advertisementId").toString());
        BusinessPrincipal current = BusinessPrincipal.currentOrNull();
        String visitorKey = current != null
                ? "u:" + current.userId()
                : (payload.get("visitorKey") == null ? null : "g:" + payload.get("visitorKey"));
        advertisementService.recordImpression(adId, visitorKey);
        return Result.success();
    }

    @PostMapping("/click")
    public Result<Void> recordClick(@RequestBody(required = false) Map<String, Object> payload) {
        if (payload == null || payload.get("advertisementId") == null) {
            return Result.error("缺少 advertisementId");
        }
        Integer adId = Integer.valueOf(payload.get("advertisementId").toString());
        advertisementService.recordClick(adId);
        return Result.success();
    }

    @PostMapping("/addViewCount")
    public Result<Void> addViewCount(@RequestParam Integer advertisementId) {
        // Legacy compatibility endpoint: records click without double-counting impression.
        advertisementService.recordClick(advertisementId);
        return Result.success();
    }

    @PostMapping("/addCompletionCount")
    public Result<Void> addCompletionCount(@RequestParam Integer advertisementId) {
        advertisementService.recordCompletion(advertisementId);
        return Result.success();
    }

    @GetMapping("/analytics")
    public Result<Map<String, Object>> analytics(
            @RequestParam(required = false) Integer advertisementId,
            @RequestParam(defaultValue = "30d") String range) {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        try {
            return Result.success(advertisementService.getAdAnalytics(
                    current.userId(), advertisementId, range, current.isAdmin()));
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }
}
