package com.wangguangwu.claim.application.domain.model.application;

/**
 * 审核提交状态。本期只维护取值，提交动作归 REQ-003。
 *
 * @author wangguangwu
 */
public enum AuditSubmitStatus {

    PENDING,
    SUBMITTED,
    FAILED
}
