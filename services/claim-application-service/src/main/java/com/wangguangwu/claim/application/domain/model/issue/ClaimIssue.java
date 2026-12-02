package com.wangguangwu.claim.application.domain.model.issue;

import com.wangguangwu.claim.application.domain.exception.IllegalStateTransitionException;
import com.wangguangwu.claim.application.domain.model.application.SignNo;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 问题件。由审核系统发起，租户补齐材料后关闭；本期只建模型，写入口归问题件需求。
 *
 * @author wangguangwu
 */
public class ClaimIssue {

    private final String issueNo;
    private final SignNo signNo;
    private final String issueData;
    private IssueStatus issueStatus;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private ClaimIssue(String issueNo, SignNo signNo, String issueData, IssueStatus issueStatus,
                       LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.issueNo = issueNo;
        this.signNo = signNo;
        this.issueData = issueData;
        this.issueStatus = issueStatus;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static ClaimIssue open(String issueNo, SignNo signNo, String issueData) {
        if (issueNo == null || issueNo.isBlank()) {
            throw new IllegalArgumentException("issueNo 不能为空");
        }
        if (issueNo.length() > 64) {
            throw new IllegalArgumentException("issueNo 长度不得超过 64");
        }
        Objects.requireNonNull(signNo, "signNo 不能为空");
        if (issueData == null || issueData.isBlank()) {
            throw new IllegalArgumentException("issueData 不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        return new ClaimIssue(issueNo, signNo, issueData, IssueStatus.OPEN, now, now);
    }

    public static ClaimIssue restore(String issueNo, SignNo signNo, String issueData, IssueStatus issueStatus,
                                     LocalDateTime createdAt, LocalDateTime updatedAt) {
        return new ClaimIssue(issueNo, signNo, issueData, issueStatus, createdAt, updatedAt);
    }

    public void resolve() {
        if (issueStatus != IssueStatus.OPEN) {
            throw new IllegalStateTransitionException("仅待处理的问题件可解决，当前状态: " + issueStatus);
        }
        this.issueStatus = IssueStatus.RESOLVED;
        this.updatedAt = LocalDateTime.now();
    }

    public void close() {
        if (issueStatus == IssueStatus.CLOSED) {
            throw new IllegalStateTransitionException("问题件已关闭");
        }
        this.issueStatus = IssueStatus.CLOSED;
        this.updatedAt = LocalDateTime.now();
    }

    public String issueNo() {
        return issueNo;
    }

    public SignNo signNo() {
        return signNo;
    }

    public String issueData() {
        return issueData;
    }

    public IssueStatus issueStatus() {
        return issueStatus;
    }

    public LocalDateTime createdAt() {
        return createdAt;
    }

    public LocalDateTime updatedAt() {
        return updatedAt;
    }
}
