package com.videohub.community.service;

import com.videohub.community.client.UserProfileClient;
import com.videohub.community.client.VideoAccessClient;
import com.videohub.community.client.VideoAccessClient.VideoAccessInfo;
import com.videohub.community.mapper.CommentMapper;
import com.videohub.community.pojo.Comment;
import com.videohub.community.pojo.CommunityContracts.UserSummary;
import com.videohub.community.pojo.Result;
import com.videohub.community.security.CommunityPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class CommentService {

    private final CommentMapper commentMapper;
    private final VideoAccessClient videoAccessClient;
    private final UserProfileClient userProfileClient;
    private final CommunityOutboxService outboxService;
    private final String commentApprovedTopic;

    public CommentService(
            CommentMapper commentMapper,
            VideoAccessClient videoAccessClient,
            UserProfileClient userProfileClient,
            CommunityOutboxService outboxService,
            @Value("${videohub.kafka.topics.comment-approved:videohub.community.comment.approved}") String commentApprovedTopic) {
        this.commentMapper = commentMapper;
        this.videoAccessClient = videoAccessClient;
        this.userProfileClient = userProfileClient;
        this.outboxService = outboxService;
        this.commentApprovedTopic = commentApprovedTopic;
    }

    @Transactional
    public Result<String> uploadComment(Comment comment, CommunityPrincipal actor) {
        if (comment == null || comment.getVideoId() == null) {
            return Result.error("缺少视频编号");
        }
        String content = comment.getContent() == null ? "" : comment.getContent().trim();
        if (content.isEmpty()) {
            return Result.error("评论内容不能为空");
        }
        if (content.length() > 1000) {
            return Result.error("评论内容最多 1000 个字符");
        }

        VideoAccessInfo access = videoAccessClient.checkAccess(comment.getVideoId(), actor.userId(), actor.roleId());
        if (!access.verified()) {
            return Result.error("无法核验视频状态，请稍后重试");
        }
        if (!access.exists() || access.deleted() || !access.visible()) {
            return Result.error("该视频不可评论或已下架");
        }

        comment.setUserId(actor.userId());
        comment.setContent(content);
        comment.setCreateTime(LocalDateTime.now());
        // Manual moderation workflow: all submissions enter pending state (status = 1).
        comment.setStatus(1);
        commentMapper.insert(comment);
        return Result.success("等待审核");
    }

    @Transactional
    public boolean approveComment(Integer commentId) {
        if (commentId == null) {
            return false;
        }
        int updated = commentMapper.approveIfPending(commentId);
        if (updated == 1) {
            Comment approved = commentMapper.getById(commentId);
            if (approved != null) {
                outboxService.enqueue(
                        commentApprovedTopic,
                        "CommentApproved.v1",
                        String.valueOf(approved.getVideoId()),
                        "comment-approved:" + approved.getCommentId(),
                        Map.of(
                                "commentId", approved.getCommentId(),
                                "videoId", approved.getVideoId(),
                                "userId", approved.getUserId()
                        )
                );
            }
            return true;
        }
        return false;
    }

    @Transactional
    public boolean rejectComment(Integer commentId) {
        if (commentId == null) {
            return false;
        }
        return commentMapper.rejectIfPending(commentId) == 1;
    }

    public List<Comment> getApprovedComments(Integer videoId) {
        if (videoId == null) {
            return List.of();
        }
        List<Comment> topLevel = commentMapper.getApprovedTopLevel(videoId);
        Set<Integer> userIds = new LinkedHashSet<>();
        for (Comment c : topLevel) {
            userIds.add(c.getUserId());
            List<Comment> children = commentMapper.getApprovedChildren(c.getCommentId());
            c.setChildComment(children);
            for (Comment child : children) {
                userIds.add(child.getUserId());
            }
        }
        Map<Integer, UserSummary> users = userProfileClient.getUserSummaries(userIds);
        for (Comment c : topLevel) {
            c.setUser(resolveUser(users, c.getUserId()));
            if (c.getChildComment() != null) {
                for (Comment child : c.getChildComment()) {
                    child.setUser(resolveUser(users, child.getUserId()));
                }
            }
        }
        return topLevel;
    }

    public List<Comment> getApprovedChildComments(Integer commentId) {
        if (commentId == null) {
            return List.of();
        }
        List<Comment> replies = commentMapper.getApprovedChildren(commentId);
        hydrateAuthors(replies);
        return replies;
    }

    public List<Comment> getPendingComments() {
        List<Comment> pending = commentMapper.getPendingComments();
        hydrateAuthors(pending);
        return pending;
    }

    @Transactional
    public Result<Comment> pinComment(Integer commentId, boolean pinned, CommunityPrincipal actor) {
        if (commentId == null) {
            return Result.error("缺少评论 ID");
        }
        Comment target = commentMapper.getById(commentId);
        if (target == null) {
            return Result.error("评论不存在");
        }
        if (target.getParentCommentId() != null) {
            return Result.error("仅支持置顶主评论");
        }
        VideoAccessInfo access = videoAccessClient.checkAccess(target.getVideoId(), actor.userId(), actor.roleId());
        if (!access.verified()) {
            throw new AccessDeniedException("无法核验视频归属权限，拒绝置顶操作");
        }
        if (!access.exists() || access.deleted()) {
            return Result.error("关联视频不存在");
        }
        if (!actor.isAdmin() && !access.canManage()) {
            throw new AccessDeniedException("仅该视频创作者或管理员可置顶或取消置顶评论");
        }

        if (pinned) {
            commentMapper.unpinAllByVideoId(target.getVideoId());
            commentMapper.updatePinState(commentId, true);
        } else {
            commentMapper.updatePinState(commentId, false);
        }
        Comment updated = commentMapper.getById(commentId);
        if (updated != null) {
            updated.setUser(userProfileClient.getUserSummaryOrFallback(updated.getUserId()));
        }
        return Result.success(updated);
    }

    @Transactional
    public Result<Void> deleteComment(Integer commentId, CommunityPrincipal actor) {
        if (commentId == null) {
            return Result.error("缺少评论 ID");
        }
        Comment target = commentMapper.getById(commentId);
        if (target == null) {
            return Result.error("评论不存在或已被删除");
        }
        boolean isCommentAuthor = Objects.equals(actor.userId(), target.getUserId());
        if (!actor.isAdmin() && !isCommentAuthor) {
            VideoAccessInfo access = videoAccessClient.checkAccess(target.getVideoId(), actor.userId(), actor.roleId());
            if (!access.verified() || !access.canManage()) {
                throw new AccessDeniedException("仅视频创作者、评论发布者或管理员可删除该评论");
            }
        }
        commentMapper.deleteCommentSubtree(commentId);
        return Result.success();
    }

    private void hydrateAuthors(List<Comment> comments) {
        if (comments == null || comments.isEmpty()) {
            return;
        }
        Set<Integer> ids = new LinkedHashSet<>();
        for (Comment c : comments) {
            if (c.getUserId() != null) {
                ids.add(c.getUserId());
            }
        }
        Map<Integer, UserSummary> users = userProfileClient.getUserSummaries(ids);
        for (Comment c : comments) {
            c.setUser(resolveUser(users, c.getUserId()));
        }
    }

    private static UserSummary resolveUser(Map<Integer, UserSummary> users, Integer userId) {
        UserSummary u = users.get(userId);
        if (u != null) {
            return u;
        }
        UserSummary fallback = new UserSummary();
        fallback.setUserId(userId);
        fallback.setNickname("未知用户");
        return fallback;
    }
}
