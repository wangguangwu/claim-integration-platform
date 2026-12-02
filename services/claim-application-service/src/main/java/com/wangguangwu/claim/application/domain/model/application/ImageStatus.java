package com.wangguangwu.claim.application.domain.model.application;

/**
 * 影像处理结果。由影像件服务异步发布。
 *
 * @author wangguangwu
 */
public enum ImageStatus {

    PENDING,
    COMPLETED,
    FAILED;

    public boolean isTerminal() {
        return this != PENDING;
    }

    public boolean isSuccessful() {
        return this == COMPLETED;
    }
}
