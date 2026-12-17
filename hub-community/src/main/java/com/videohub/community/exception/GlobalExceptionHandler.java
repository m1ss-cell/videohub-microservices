package com.videohub.community.exception;

import com.videohub.community.pojo.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Result<Void>> handleAccessDenied(AccessDeniedException e) {
        String msg = (e.getMessage() != null && !e.getMessage().isBlank()) ? e.getMessage() : "无权限执行此操作";
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Result.error(msg));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Result<Void>> handleIllegalArgument(IllegalArgumentException e) {
        String msg = (e.getMessage() != null && !e.getMessage().isBlank()) ? e.getMessage() : "请求参数不合法";
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Result.error(msg));
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        LOGGER.error("Unhandled exception in hub-community", e);
        String msg = (e.getMessage() != null && !e.getMessage().isBlank()) ? e.getMessage() : "操作失败";
        return Result.error(msg);
    }
}
