package com.videohub.business.service;

import com.videohub.business.mapper.BusinessMapper;
import com.videohub.business.pojo.BusinessModels.AdSlot;
import com.videohub.business.pojo.BusinessModels.AdSlotOrder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdOrderService {
    private static final Map<Integer, BigDecimal> OFFICIAL_PRICES = new LinkedHashMap<>();

    static {
        OFFICIAL_PRICES.put(1, new BigDecimal("1000.00"));
        OFFICIAL_PRICES.put(7, new BigDecimal("6800.00"));
        OFFICIAL_PRICES.put(30, new BigDecimal("26800.00"));
        OFFICIAL_PRICES.put(90, new BigDecimal("75000.00"));
        OFFICIAL_PRICES.put(365, new BigDecimal("280000.00"));
    }

    private final BusinessMapper mapper;

    public AdOrderService(BusinessMapper mapper) {
        this.mapper = mapper;
    }

    public List<Map<String, Object>> getPricingPlans() {
        List<Map<String, Object>> plans = new ArrayList<>();
        plans.add(plan(1, "1 天体验", "", "适合短期活动预热或快速测试素材点击率。"));
        plans.add(plan(7, "7 天周卡", "97折", "覆盖完整自然周，适合新品上线推广。"));
        plans.add(plan(30, "30 天月卡", "推荐", "稳定持续曝光，适合品牌长期引流。"));
        plans.add(plan(90, "90 天季卡", "优惠", "季度连续投放，巩固平台用户心智。"));
        plans.add(plan(365, "365 天年卡", "超值", "全年常驻轮播推广，最大化品牌声量。"));
        return plans;
    }

    private static Map<String, Object> plan(int days, String label, String badge, String desc) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("days", days);
        m.put("label", label);
        m.put("badge", badge);
        m.put("desc", desc);
        m.put("price", OFFICIAL_PRICES.get(days));
        return m;
    }

    @Transactional
    public AdSlotOrder createOrder(Integer masterId, Integer leaseTerm) {
        BigDecimal officialPrice = leaseTerm == null ? null : OFFICIAL_PRICES.get(leaseTerm);
        if (officialPrice == null) {
            throw new IllegalArgumentException("不支持的广告位租期套餐：" + leaseTerm);
        }
        AdSlotOrder order = new AdSlotOrder();
        order.setMasterId(masterId);
        order.setLeaseTerm(leaseTerm);
        order.setTotal(officialPrice);
        order.setCreateTime(LocalDateTime.now());
        order.setStatus(0);
        order.setPaymentStatus("UNPAID");
        mapper.createOrder(order);
        return order;
    }

    @Transactional
    public AdSlotOrder confirmPayment(Integer orderId, Integer masterId) {
        if (orderId == null || masterId == null) {
            throw new IllegalArgumentException("订单参数不完整");
        }
        int updated = mapper.confirmOrderPayment(orderId, masterId, LocalDateTime.now());
        if (updated != 1) {
            AdSlotOrder existing = mapper.findOrderById(orderId);
            if (existing == null || !masterId.equals(existing.getMasterId())) {
                throw new IllegalArgumentException("订单不存在或无权操作");
            }
            if ("PAID".equals(existing.getPaymentStatus())) {
                return existing;
            }
            throw new IllegalStateException("订单当前状态无法完成支付确认");
        }
        return mapper.findOrderById(orderId);
    }

    public List<AdSlotOrder> getUsableOrders(Integer userId) {
        return mapper.getUsableOrdersByUserId(userId);
    }

    public List<AdSlotOrder> getAllOrders(Integer userId) {
        return mapper.getAllOrdersByUserId(userId);
    }

    @Transactional
    public void legacyUseOrder(Integer orderId) {
        if (orderId != null) {
            mapper.legacyUseOrder(orderId);
        }
    }

    // Legacy AdSlot operations
    @Transactional
    public void addAdSlot(Double price) {
        mapper.addAdSlot(price == null ? BigDecimal.ZERO : BigDecimal.valueOf(price));
    }

    @Transactional
    public void updateAdSlot(Integer adSlotId) {
        mapper.toggleAdSlotStatus(adSlotId);
    }

    public List<AdSlot> getUsableAdSlots() {
        return mapper.getUsableAdSlots();
    }

    @Transactional
    public void useLegacyAdSlot(Integer adSlotId) {
        mapper.useLegacyAdSlot(adSlotId);
    }
}
