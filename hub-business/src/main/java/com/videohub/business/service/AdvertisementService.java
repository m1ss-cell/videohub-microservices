package com.videohub.business.service;

import com.videohub.business.mapper.BusinessMapper;
import com.videohub.business.pojo.BusinessModels.AdDailyStat;
import com.videohub.business.pojo.BusinessModels.AdSlotOrder;
import com.videohub.business.pojo.BusinessModels.Advertisement;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class AdvertisementService {

    private final BusinessMapper mapper;
    private final OssUrlSigner ossUrlSigner;

    public AdvertisementService(BusinessMapper mapper, OssUrlSigner ossUrlSigner) {
        this.mapper = mapper;
        this.ossUrlSigner = ossUrlSigner;
    }

    @Transactional(rollbackFor = Exception.class)
    public Advertisement uploadAdvertisement(Advertisement ad, Integer uploaderId) {
        if (ad == null || uploaderId == null) {
            throw new IllegalArgumentException("参数不完整");
        }
        if (ad.getTitle() == null || ad.getTitle().isBlank()
                || ad.getFilePath() == null || ad.getFilePath().isBlank()
                || ad.getCoverImg() == null || ad.getCoverImg().isBlank()) {
            throw new IllegalArgumentException("请完整填写广告标题、封面和落地页链接");
        }

        AdSlotOrder chosenOrder;
        if (ad.getAdSlotOrderId() != null) {
            chosenOrder = mapper.findOrderById(ad.getAdSlotOrderId());
            if (chosenOrder == null
                    || !uploaderId.equals(chosenOrder.getMasterId())
                    || !"PAID".equals(chosenOrder.getPaymentStatus())
                    || !Integer.valueOf(0).equals(chosenOrder.getStatus())) {
                throw new IllegalStateException("所选广告位订单不可用或尚未完成支付");
            }
        } else {
            List<AdSlotOrder> usable = mapper.getUsableOrdersByUserId(uploaderId);
            if (usable == null || usable.isEmpty()) {
                throw new IllegalStateException("没有已支付的可用广告位额度，请先购买并完成支付");
            }
            chosenOrder = usable.get(0);
        }

        // Atomic conditional update prevents double-spend when two requests race on the same paid order.
        int consumed = mapper.consumePaidOrder(chosenOrder.getAdSlotOrderId(), uploaderId);
        if (consumed != 1) {
            throw new IllegalStateException("广告位额度已被使用，请刷新后重试");
        }

        int leaseDays = (chosenOrder.getLeaseTerm() == null || chosenOrder.getLeaseTerm() < 1)
                ? 30 : chosenOrder.getLeaseTerm();
        LocalDateTime now = LocalDateTime.now();

        ad.setUploaderId(uploaderId);
        ad.setAdSlotOrderId(chosenOrder.getAdSlotOrderId());
        ad.setStatus("PENDING");
        ad.setStartTime(now);
        ad.setEndTime(now.plusDays(leaseDays));
        mapper.insertAdvertisement(ad);
        return enrich(mapper.findAdById(ad.getAdvertisementId()));
    }

    @Transactional(rollbackFor = Exception.class)
    public Advertisement reviewAdvertisement(Integer adId, boolean approved) {
        if (adId == null) {
            throw new IllegalArgumentException("缺少广告编号");
        }
        String nextStatus = approved ? "ACTIVE" : "REJECTED";
        // Conditional update WHERE status='PENDING' ensures repeated rejection refunds quota at most once.
        int updated = mapper.reviewAdIfPending(adId, nextStatus);
        Advertisement ad = mapper.findAdById(adId);
        if (ad == null) {
            throw new IllegalArgumentException("广告不存在");
        }
        if (updated == 1 && !approved && ad.getAdSlotOrderId() != null) {
            mapper.refundOrderQuota(ad.getAdSlotOrderId());
        }
        return enrich(ad);
    }

    @Transactional
    public Advertisement updateStatus(Integer adId, String targetStatus, Integer actorUserId, boolean isAdmin) {
        Advertisement existing = mapper.findAdById(adId);
        if (existing == null) {
            throw new IllegalArgumentException("广告不存在");
        }
        if (!isAdmin && !actorUserId.equals(existing.getUploaderId())) {
            throw new AccessDeniedException("仅广告主本人或管理员可调整该广告状态");
        }
        String norm = targetStatus == null ? "" : targetStatus.trim().toUpperCase(Locale.ROOT);
        if (!"ACTIVE".equals(norm) && !"PAUSED".equals(norm)) {
            throw new IllegalArgumentException("仅支持 PAUSED 或 ACTIVE 状态切换");
        }
        if (!isAdmin && "PENDING".equals(existing.getStatus())) {
            throw new IllegalStateException("待审核广告需由平台管理员审核通过后方可投放");
        }
        if ("REJECTED".equals(existing.getStatus()) || "EXPIRED".equals(existing.getStatus())) {
            throw new IllegalStateException("已驳回或已过期的广告不可重新启用");
        }
        mapper.updateAdStatus(adId, norm);
        return enrich(mapper.findAdById(adId));
    }

    public List<Advertisement> getPendingAds() {
        List<Advertisement> list = mapper.getPendingAds();
        list.forEach(this::enrich);
        return list;
    }

    public Advertisement getAdvertisementInfo(Integer adId) {
        mapper.expireOutdatedAds();
        return enrich(mapper.findAdById(adId));
    }

    public List<Advertisement> getAdsByUserId(Integer userId) {
        mapper.expireOutdatedAds();
        List<Advertisement> list = mapper.getAdsByUserId(userId);
        list.forEach(this::enrich);
        return list;
    }

    public Advertisement getRandomAdvertisement() {
        mapper.expireOutdatedAds();
        List<Advertisement> list = mapper.getRandomActiveAds(1);
        return list.isEmpty() ? null : enrich(list.get(0));
    }

    public List<Advertisement> getRandomAdvertisements(Integer count) {
        mapper.expireOutdatedAds();
        int safe = (count == null || count < 1) ? 3 : Math.min(count, 10);
        List<Advertisement> list = mapper.getRandomActiveAds(safe);
        list.forEach(this::enrich);
        return list;
    }

    @Transactional
    public void recordImpression(Integer adId, String visitorKey) {
        if (adId == null) return;
        LocalDate today = LocalDate.now();
        String key = (visitorKey == null || visitorKey.isBlank()) ? "anon:" + UUID.randomUUID() : visitorKey.trim();
        int uniqueInc = mapper.insertAdDailyVisitor(adId, today, key) > 0 ? 1 : 0;
        mapper.incrementAdImpression(adId, uniqueInc);
        mapper.incrementAdDailyImpression(adId, today, uniqueInc);
    }

    @Transactional
    public void recordClick(Integer adId) {
        if (adId == null) return;
        mapper.incrementAdClick(adId);
        mapper.incrementAdDailyClick(adId, LocalDate.now());
    }

    @Transactional
    public void recordCompletion(Integer adId) {
        if (adId == null) return;
        mapper.incrementAdCompletion(adId);
        mapper.incrementAdDailyCompletion(adId, LocalDate.now());
    }

    public Map<String, Object> getAdAnalytics(Integer actorUserId, Integer adId, String range, boolean isAdmin) {
        LocalDate end = LocalDate.now();
        int days = "7d".equalsIgnoreCase(range) ? 7 : ("90d".equalsIgnoreCase(range) ? 90 : 30);
        LocalDate start = end.minusDays(days - 1L);

        List<AdDailyStat> daily;
        if (adId != null) {
            Advertisement ad = mapper.findAdById(adId);
            if (ad == null) {
                throw new IllegalArgumentException("广告不存在");
            }
            if (!isAdmin && !actorUserId.equals(ad.getUploaderId())) {
                throw new AccessDeniedException("无权限查看该广告的效果报表");
            }
            daily = mapper.getAdDailyStats(adId, start, end);
        } else {
            daily = mapper.getAdvertiserDailyStats(actorUserId, start, end);
        }

        long impressions = 0, uniqueVisitors = 0, clicks = 0, completions = 0;
        for (AdDailyStat d : daily) {
            impressions += d.getImpressions() == null ? 0 : d.getImpressions();
            uniqueVisitors += d.getUniqueVisitors() == null ? 0 : d.getUniqueVisitors();
            clicks += d.getClicks() == null ? 0 : d.getClicks();
            completions += d.getCompletions() == null ? 0 : d.getCompletions();
        }
        Double ctr = impressions > 0 ? Math.round(clicks * 10000.0 / impressions) / 100.0 : null;

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("impressions", impressions);
        summary.put("uniqueVisitors", uniqueVisitors);
        summary.put("clicks", clicks);
        summary.put("completions", completions);
        summary.put("ctr", ctr);
        summary.put("ctrDisplay", ctr == null ? "暂无数据" : ctr + "%");

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("range", range == null ? "30d" : range);
        res.put("summary", summary);
        res.put("dailyTrend", daily);
        return res;
    }

    private Advertisement enrich(Advertisement ad) {
        if (ad == null) return null;
        int imp = ad.getImpressionCount() == null ? 0 : ad.getImpressionCount();
        int clk = ad.getClickCount() == null ? 0 : ad.getClickCount();
        ad.setCtr(imp > 0 ? Math.round(clk * 10000.0 / imp) / 100.0 : 0.0);
        ad.setCoverImg(ossUrlSigner.signIfOwned(ad.getCoverImg()));
        return ad;
    }
}
