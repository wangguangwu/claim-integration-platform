package com.wangguangwu.claim.application.domain.model.application;

/**
 * 申请生命周期主状态。对外展示与业务流转都以该状态为准。
 *
 * @author wangguangwu
 */
public enum ApplicationStatus {

    PROCESSING,
    ISSUE_PENDING,
    ACCEPTED,
    REJECTED,
    SUBMITTED,
    CASE_CREATED;

    public boolean isTerminal() {
        return this == CASE_CREATED;
    }
}
