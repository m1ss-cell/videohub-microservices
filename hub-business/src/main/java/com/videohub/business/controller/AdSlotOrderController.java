package com.videohub.business.controller;

import com.videohub.business.pojo.BusinessModels.AdSlotOrder;
import com.videohub.business.pojo.Result;
import com.videohub.business.security.BusinessPrincipal;
import com.videohub.business.service.AdOrderService;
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
@RequestMapping("/adSlotOrder")
public class AdSlotOrderController {

    private final AdOrderService adOrderService;

    public AdSlotOrderController(AdOrderService adOrderService) {
        this.adOrderService = adOrderService;
    }

    @GetMapping("/plans")
    public Result<List<Map<String, Object>>> getPlans() {
        return Result.success(adOrderService.getPricingPlans());
    }

    @PostMapping("/createOrder")
    public Result<AdSlotOrder> createOrder(@RequestBody(required = false) AdSlotOrder order) {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        try {
            return Result.success(adOrderService.createOrder(current.userId(), order == null ? null : order.getLeaseTerm()));
        } catch (IllegalArgumentException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/confirmPayment")
    public Result<AdSlotOrder> confirmPayment(@RequestParam Integer orderId) {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        try {
            return Result.success(adOrderService.confirmPayment(orderId, current.userId()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return Result.error(e.getMessage());
        }
    }

    @GetMapping("/getUsableAdSlot")
    public Result<List<AdSlotOrder>> getUsableAdSlot(@RequestParam(required = false) Integer userId) {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        if (userId != null && !userId.equals(current.userId()) && !current.isAdmin()) {
            throw new AccessDeniedException("无权限查看其他广告主的订单额度");
        }
        return Result.success(adOrderService.getUsableOrders(userId != null ? userId : current.userId()));
    }

    @GetMapping("/myOrders")
    public Result<List<AdSlotOrder>> getMyOrders() {
        BusinessPrincipal current = BusinessPrincipal.requireCurrent();
        return Result.success(adOrderService.getAllOrders(current.userId()));
    }

    @PostMapping("/useAdSlot")
    public Result<Void> useAdSlot(@RequestParam Integer adSlotId) {
        adOrderService.legacyUseOrder(adSlotId);
        return Result.success();
    }
}
