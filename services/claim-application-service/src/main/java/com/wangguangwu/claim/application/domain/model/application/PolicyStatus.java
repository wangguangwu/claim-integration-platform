package com.wangguangwu.claim.application.domain.model.application;

/**
 * 保单校验结果。由保单有效性服务异步发布。
 *
 * @author wangguangwu
 */
public enum PolicyStatus {

    PENDING,
    PASSED,
    FAILED;

    public boolean isTerminal() {
        return this != PENDING;
    }

    public boolean isSuccessful() {
        return this == PASSED;
    }
}
