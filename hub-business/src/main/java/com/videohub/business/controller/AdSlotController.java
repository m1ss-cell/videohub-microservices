package com.videohub.business.controller;

import com.videohub.business.pojo.BusinessModels.AdSlot;
import com.videohub.business.pojo.Result;
import com.videohub.business.service.AdOrderService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/adSlot")
public class AdSlotController {

    private final AdOrderService adOrderService;

    public AdSlotController(AdOrderService adOrderService) {
        this.adOrderService = adOrderService;
    }

    @PostMapping("/addAdSlot")
    public Result<Void> addAdSlot(@RequestParam Double price) {
        adOrderService.addAdSlot(price);
        return Result.success();
    }

    @PostMapping("/updateAdSlot")
    public Result<Void> updateAdSlot(@RequestParam Integer adSlotId) {
        adOrderService.updateAdSlot(adSlotId);
        return Result.success();
    }

    @GetMapping("/getUsable")
    public Result<List<AdSlot>> getUsable() {
        return Result.success(adOrderService.getUsableAdSlots());
    }

    @PostMapping("/useAdSlot")
    public Result<Void> useAdSlot(@RequestParam Integer adSlotId) {
        adOrderService.useLegacyAdSlot(adSlotId);
        return Result.success();
    }
}
