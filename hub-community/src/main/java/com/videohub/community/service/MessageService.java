package com.videohub.community.service;

import com.videohub.community.client.UserProfileClient;
import com.videohub.community.mapper.FollowMapper;
import com.videohub.community.mapper.MessageMapper;
import com.videohub.community.pojo.CommunityContracts.UserSummary;
import com.videohub.community.pojo.Message;
import com.videohub.community.pojo.Result;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class MessageService {
    private static final int NON_MUTUAL_LIMIT = 3;

    private final MessageMapper messageMapper;
    private final FollowMapper followMapper;
    private final UserProfileClient userProfileClient;

    public MessageService(
            MessageMapper messageMapper,
            FollowMapper followMapper,
            UserProfileClient userProfileClient) {
        this.messageMapper = messageMapper;
        this.followMapper = followMapper;
        this.userProfileClient = userProfileClient;
    }

    private Map<String, Object> buildQuotaState(Integer senderId, Integer receiverId) {
        boolean iFollow = followMapper.existsFollow(senderId, receiverId) > 0;
        boolean followsMe = followMapper.existsFollow(receiverId, senderId) > 0;
        boolean isMutual = iFollow && followsMe;

        int sentCount = messageMapper.countSentMessages(senderId, receiverId);
        int replyCount = messageMapper.countSentMessages(receiverId, senderId);

        boolean unlimited = isMutual || replyCount > 0;
        int remainingMessages = unlimited ? -1 : Math.max(0, NON_MUTUAL_LIMIT - sentCount);
        boolean canSend = unlimited || remainingMessages > 0;

        Map<String, Object> state = new LinkedHashMap<>();
        state.put("iFollow", iFollow);
        state.put("followsMe", followsMe);
        state.put("isMutual", isMutual);
        state.put("sentCount", sentCount);
        state.put("replyCount", replyCount);
        state.put("unlimited", unlimited);
        state.put("remainingMessages", remainingMessages);
        state.put("canSend", canSend);
        return state;
    }

    @Transactional
    public Result<Message> sendMessage(Message message) {
        if (message == null || message.getSenderId() == null || message.getReceiverId() == null) {
            return Result.error("发送方或接收方不能为空");
        }
        if (message.getSenderId().equals(message.getReceiverId())) {
            return Result.error("不能给自己发送私信");
        }
        String content = message.getContent() == null ? "" : message.getContent().trim();
        if (content.isEmpty()) {
            return Result.error("消息内容不能为空");
        }
        if (content.length() > 1000) {
            return Result.error("单条消息最多 1000 个字符");
        }

        // Acquire transaction-scoped advisory lock per conversation pair to serialize concurrent sends.
        messageMapper.acquireConversationLock(message.getSenderId(), message.getReceiverId());

        Map<String, Object> quota = buildQuotaState(message.getSenderId(), message.getReceiverId());
        if (!Boolean.TRUE.equals(quota.get("canSend"))) {
            return Result.error("非互关好友在对方回复或互关前最多只能发送 3 条消息");
        }

        message.setContent(content);
        message.setStatus(1);
        if (message.getTime() == null) {
            message.setTime(LocalDateTime.now());
        }
        messageMapper.insert(message);
        return Result.success(message);
    }

    @Transactional
    public Message insertSystemNotification(Integer senderId, Integer receiverId, String content) {
        Message msg = new Message();
        msg.setSenderId(senderId);
        msg.setReceiverId(receiverId);
        msg.setContent(content);
        msg.setStatus(1);
        msg.setTime(LocalDateTime.now());
        messageMapper.insert(msg);
        return msg;
    }

    @Transactional
    public void updateMessage(Integer userId) {
        messageMapper.markAllReadForUser(userId);
    }

    public List<Message> getByUserId(Integer userId) {
        return messageMapper.getByUserId(userId);
    }

    public List<Map<String, Object>> getContacts(Integer userId) {
        if (userId == null) {
            return List.of();
        }
        Set<Integer> followingSet = new LinkedHashSet<>(followMapper.getFollowing(userId));
        Set<Integer> followerSet = new LinkedHashSet<>(followMapper.getFollower(userId));
        List<Integer> partnerIds = messageMapper.getPartnerIds(userId);

        Set<Integer> allIds = new LinkedHashSet<>();
        allIds.addAll(followingSet);
        allIds.addAll(followerSet);
        if (partnerIds != null) {
            allIds.addAll(partnerIds);
        }
        allIds.remove(userId);

        Map<Integer, UserSummary> userMap = userProfileClient.getUserSummaries(allIds);
        List<Map<String, Object>> contacts = new ArrayList<>();
        for (Integer targetId : allIds) {
            if (targetId == null) continue;
            UserSummary targetUser = userMap.get(targetId);
            if (targetUser == null) continue;

            Message lastMessage = messageMapper.getLastMessage(userId, targetId);
            int unreadCount = messageMapper.countUnreadFrom(userId, targetId);
            Map<String, Object> quota = buildQuotaState(userId, targetId);

            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("user", targetUser);
            entry.put("unreadCount", unreadCount);
            entry.put("lastMessage", lastMessage);
            entry.putAll(quota);
            contacts.add(entry);
        }

        contacts.sort(Comparator
                .comparingInt((Map<String, Object> c) -> ((Number) c.get("unreadCount")).intValue() > 0 ? 0 : 1)
                .thenComparing((Map<String, Object> c) -> {
                    Message m = (Message) c.get("lastMessage");
                    return m != null && m.getTime() != null ? m.getTime() : LocalDateTime.MIN;
                }, Comparator.reverseOrder())
                .thenComparingInt((Map<String, Object> c) -> Boolean.TRUE.equals(c.get("isMutual")) ? 0 : 1));

        return contacts;
    }

    @Transactional
    public Map<String, Object> getConversationDetail(Integer userId, Integer targetId) {
        messageMapper.markConversationRead(userId, targetId);
        List<Message> messages = messageMapper.getConversation(userId, targetId);
        Map<String, Object> detail = buildQuotaState(userId, targetId);
        detail.put("messages", messages);
        return detail;
    }

    @Transactional
    public void markConversationRead(Integer userId, Integer targetId) {
        messageMapper.markConversationRead(userId, targetId);
    }
}
