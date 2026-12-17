package com.videohub.community.controller;

import com.videohub.community.pojo.Message;
import com.videohub.community.pojo.Result;
import com.videohub.community.security.CommunityAuthContext;
import com.videohub.community.security.CommunityPrincipal;
import com.videohub.community.service.MessageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/message")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @PostMapping("/sendMessage")
    public Result<Message> sendMessage(@RequestBody Message message) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        if (message == null || message.getReceiverId() == null || message.getReceiverId().equals(current.userId())) {
            return Result.error("无效的私信接收人");
        }
        message.setSenderId(current.userId());
        message.setTime(LocalDateTime.now());
        return messageService.sendMessage(message);
    }

    @PostMapping("/updateMessage")
    public Result<Void> updateMessage(@RequestParam(required = false) Integer userId) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        CommunityAuthContext.requireSelfOnly(userId);
        messageService.updateMessage(current.userId());
        return Result.success();
    }

    @GetMapping("/getByUserId")
    public Result<List<Message>> getByUserId(@RequestParam(required = false) Integer userId) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        CommunityAuthContext.requireSelfOnly(userId);
        return Result.success(messageService.getByUserId(current.userId()));
    }

    @GetMapping("/contacts")
    public Result<List<Map<String, Object>>> getContacts(@RequestParam(required = false) Integer userId) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        CommunityAuthContext.requireSelfOnly(userId);
        return Result.success(messageService.getContacts(current.userId()));
    }

    @GetMapping("/conversation")
    public Result<Map<String, Object>> getConversation(
            @RequestParam(required = false) Integer userId,
            @RequestParam Integer targetId) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        CommunityAuthContext.requireSelfOnly(userId);
        return Result.success(messageService.getConversationDetail(current.userId(), targetId));
    }

    @PostMapping("/markRead")
    public Result<Void> markRead(
            @RequestParam(required = false) Integer userId,
            @RequestParam Integer targetId) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        CommunityAuthContext.requireSelfOnly(userId);
        messageService.markConversationRead(current.userId(), targetId);
        return Result.success();
    }
}
