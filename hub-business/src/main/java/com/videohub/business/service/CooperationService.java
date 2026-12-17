package com.videohub.business.service;

import com.videohub.business.mapper.BusinessMapper;
import com.videohub.business.pojo.BusinessModels.CooperationRequest;
import com.videohub.business.pojo.BusinessModels.CreatorPartnerDto;
import com.videohub.business.pojo.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class CooperationService {
    private static final List<String> COOPERATION_TYPES = List.of(
            "定制商单视频", "片头/片中口播植入", "联名共创推广", "直播/活动联合宣发", "长期品牌代言");
    private static final List<String> CONTACT_METHODS = List.of("MESSAGE", "EMAIL", "WECHAT", "PHONE");

    private final BusinessMapper mapper;
    private final BusinessOutboxService outboxService;
    private final String cooperationChangedTopic;

    public CooperationService(
            BusinessMapper mapper,
            BusinessOutboxService outboxService,
            @Value("${videohub.kafka.topics.cooperation-changed:videohub.business.cooperation.changed}") String cooperationChangedTopic) {
        this.mapper = mapper;
        this.outboxService = outboxService;
        this.cooperationChangedTopic = cooperationChangedTopic;
    }

    public Map<String, Object> getOptions(Integer currentUserId) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("cooperationTypes", COOPERATION_TYPES);
        res.put("contactMethods", CONTACT_METHODS);
        res.put("creators", listCreators(currentUserId));
        return res;
    }

    public List<CreatorPartnerDto> listCreators(Integer currentUserId) {
        return mapper.listCreators(currentUserId == null ? -1 : currentUserId);
    }

    @Transactional
    public Result<CooperationRequest> createRequest(Integer initiatorId, CooperationRequest req) {
        if (req == null || req.getTargetUserId() == null) {
            return Result.error("请选择合作对象");
        }
        if (initiatorId.equals(req.getTargetUserId())) {
            return Result.error("不能向自己发送合作邀约");
        }
        String type = req.getCooperationType() == null ? "" : req.getCooperationType().trim();
        if (type.isEmpty()) {
            return Result.error("请选择合作类型");
        }
        req.setInitiatorId(initiatorId);
        req.setCooperationType(type);
        if (req.getContactMethod() == null || req.getContactMethod().isBlank()) {
            req.setContactMethod("MESSAGE");
        }
        if (req.getContactInfo() == null) req.setContactInfo("");
        if (req.getSubject() == null) req.setSubject("");
        if (req.getDetail() == null) req.setDetail("");

        mapper.insertCooperation(req);
        CooperationRequest saved = mapper.findCooperationById(req.getRequestId());

        String msgContent = "【商业合作邀约】" + saved.getCooperationType()
                + (saved.getSubject().isBlank() ? "" : " - " + saved.getSubject());
        outboxService.enqueue(
                cooperationChangedTopic,
                "CooperationChanged.v1",
                String.valueOf(saved.getRequestId()),
                "coop:" + saved.getRequestId() + ":v" + saved.getVersion() + ":to:" + saved.getTargetUserId(),
                Map.of(
                        "requestId", saved.getRequestId(),
                        "version", saved.getVersion(),
                        "status", saved.getStatus(),
                        "senderId", saved.getInitiatorId(),
                        "receiverId", saved.getTargetUserId(),
                        "messageContent", msgContent
                )
        );
        return Result.success(saved);
    }

    public Map<String, Object> getMyRequests(Integer userId) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("sent", mapper.findSentCooperations(userId));
        res.put("received", mapper.findReceivedCooperations(userId));
        return res;
    }

    @Transactional
    public Result<CooperationRequest> updateStatus(
            Integer actorUserId, boolean isAdmin, Integer requestId, String nextStatus, String replyNote) {
        CooperationRequest existing = mapper.findCooperationById(requestId);
        if (existing == null) {
            return Result.error("合作邀请不存在");
        }
        String norm = nextStatus == null ? "" : nextStatus.trim().toUpperCase(Locale.ROOT);
        boolean isTarget = actorUserId.equals(existing.getTargetUserId());
        boolean isInitiator = actorUserId.equals(existing.getInitiatorId());

        if ("ACCEPTED".equals(norm) || "REJECTED".equals(norm)) {
            if (!isTarget && !isAdmin) {
                throw new AccessDeniedException("仅受邀方或管理员可接受或拒绝合作邀请");
            }
        } else if ("CANCELLED".equals(norm)) {
            if (!isInitiator && !isAdmin) {
                throw new AccessDeniedException("仅发起方或管理员可撤回合作邀请");
            }
        } else {
            return Result.error("不支持的合作状态：" + nextStatus);
        }

        int updated = mapper.updateCooperationStatusIfCurrent(requestId, "PENDING", norm, replyNote);
        if (updated != 1) {
            return Result.error("当前合作邀请状态已变更，无法重复操作");
        }

        CooperationRequest updatedReq = mapper.findCooperationById(requestId);
        Integer notifyReceiver = isTarget ? updatedReq.getInitiatorId() : updatedReq.getTargetUserId();
        String msgContent = "【商业合作进度通知】邀请 #" + updatedReq.getRequestId() + " 已更新为 " + norm
                + (replyNote == null || replyNote.isBlank() ? "" : "（" + replyNote.trim() + "）");
        outboxService.enqueue(
                cooperationChangedTopic,
                "CooperationChanged.v1",
                String.valueOf(updatedReq.getRequestId()),
                "coop:" + updatedReq.getRequestId() + ":v" + updatedReq.getVersion() + ":to:" + notifyReceiver,
                Map.of(
                        "requestId", updatedReq.getRequestId(),
                        "version", updatedReq.getVersion(),
                        "status", updatedReq.getStatus(),
                        "senderId", actorUserId,
                        "receiverId", notifyReceiver,
                        "messageContent", msgContent
                )
        );
        return Result.success(updatedReq);
    }
}
