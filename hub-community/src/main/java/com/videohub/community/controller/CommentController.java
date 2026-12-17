package com.videohub.community.controller;

import com.videohub.community.pojo.Comment;
import com.videohub.community.pojo.Result;
import com.videohub.community.security.CommunityAuthContext;
import com.videohub.community.security.CommunityPrincipal;
import com.videohub.community.service.CommentService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/comment")
public class CommentController {

    private final CommentService commentService;

    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    @PostMapping("/upload")
    public Result<String> uploadComment(@RequestBody Comment comment) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        return commentService.uploadComment(comment, current);
    }

    @PutMapping("/{commentId}/pin")
    public Result<Comment> pinComment(
            @PathVariable Integer commentId,
            @RequestParam(defaultValue = "true") boolean pinned) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        return commentService.pinComment(commentId, pinned, current);
    }

    @DeleteMapping("/{commentId}")
    public Result<Void> deleteComment(@PathVariable Integer commentId) {
        CommunityPrincipal current = CommunityAuthContext.requireCurrentUser();
        return commentService.deleteComment(commentId, current);
    }

    @GetMapping("/get")
    public Result<List<Comment>> getComment(@RequestParam Integer videoId) {
        return Result.success(commentService.getApprovedComments(videoId));
    }

    @GetMapping("/getChildComment")
    public Result<List<Comment>> getChildComment(@RequestParam Integer commentId) {
        return Result.success(commentService.getApprovedChildComments(commentId));
    }

    @GetMapping("/getCheckingComments")
    public Result<List<Comment>> getCheckingComments() {
        return Result.success(commentService.getPendingComments());
    }

    @PutMapping("/review")
    public Result<Void> reviewComment(@RequestParam Integer commentId) {
        commentService.approveComment(commentId);
        return Result.success();
    }

    @PutMapping("/reject")
    public Result<Void> rejectComment(@RequestParam Integer commentId) {
        commentService.rejectComment(commentId);
        return Result.success();
    }
}
