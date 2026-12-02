package com.wangguangwu.claim.application.domain.model.issue;

/**
 * 问题件状态。
 *
 * @author wangguangwu
 */
public enum IssueStatus {

    OPEN,
    RESOLVED,
    CLOSED;

    public boolean isTerminal() {
        return this != OPEN;
    }
}
