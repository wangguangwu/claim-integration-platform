package com.wangguangwu.claim.application.domain.model.application;

import com.wangguangwu.claim.application.domain.exception.IllegalStateTransitionException;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 理赔申请聚合根。状态只能经由本类的方法推进，外部不得直接改写状态字段。
 * <p>
 * 批次隔离：所有处理结果必须携带当前 {@code process_batch_no}，不一致时丢弃，避免上一轮
 * 异步结果推进新一轮状态。
 *
 * @author wangguangwu
 */
public class ClaimApplication {

    private final SignNo signNo;
    private final TenantId tenantId;
    private final String tenantBizNo;

    private ProcessBatchNo currentBatchNo;
    private PolicyStatus policyStatus;
    private ImageStatus imageStatus;
    private AcceptanceStatus acceptanceStatus;
    private AuditSubmitStatus auditSubmitStatus;
    private ApplicationStatus status;

    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    private ClaimApplication(SignNo signNo,
                             TenantId tenantId,
                             String tenantBizNo,
                             ProcessBatchNo currentBatchNo,
                             PolicyStatus policyStatus,
                             ImageStatus imageStatus,
                             AcceptanceStatus acceptanceStatus,
                             AuditSubmitStatus auditSubmitStatus,
                             ApplicationStatus status,
                             LocalDateTime createdAt,
                             LocalDateTime updatedAt) {
        this.signNo = signNo;
        this.tenantId = tenantId;
        this.tenantBizNo = tenantBizNo;
        this.currentBatchNo = currentBatchNo;
        this.policyStatus = policyStatus;
        this.imageStatus = imageStatus;
        this.acceptanceStatus = acceptanceStatus;
        this.auditSubmitStatus = auditSubmitStatus;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    /**
     * 首次签收：生成受理中状态，两个专业服务结果均为待处理。
     */
    public static ClaimApplication sign(SignNo signNo, TenantId tenantId, String tenantBizNo, ProcessBatchNo batchNo) {
        Objects.requireNonNull(signNo, "signNo 不能为空");
        Objects.requireNonNull(tenantId, "tenantId 不能为空");
        Objects.requireNonNull(batchNo, "batchNo 不能为空");
        if (tenantBizNo == null || tenantBizNo.isBlank()) {
            throw new IllegalArgumentException("tenantBizNo 不能为空");
        }
        if (tenantBizNo.length() > 128) {
            throw new IllegalArgumentException("tenantBizNo 长度不得超过 128");
        }
        LocalDateTime now = LocalDateTime.now();
        return new ClaimApplication(signNo, tenantId, tenantBizNo.strip(), batchNo,
                PolicyStatus.PENDING, ImageStatus.PENDING, AcceptanceStatus.PENDING, AuditSubmitStatus.PENDING,
                ApplicationStatus.PROCESSING, now, now);
    }

    /**
     * 仓储重建。仅供持久化层还原数据库中的当前状态，业务代码不得调用。
     */
    public static ClaimApplication restore(SignNo signNo,
                                           TenantId tenantId,
                                           String tenantBizNo,
                                           ProcessBatchNo currentBatchNo,
                                           PolicyStatus policyStatus,
                                           ImageStatus imageStatus,
                                           AcceptanceStatus acceptanceStatus,
                                           AuditSubmitStatus auditSubmitStatus,
                                           ApplicationStatus status,
                                           LocalDateTime createdAt,
                                           LocalDateTime updatedAt) {
        return new ClaimApplication(signNo, tenantId, tenantBizNo, currentBatchNo, policyStatus, imageStatus,
                acceptanceStatus, auditSubmitStatus, status, createdAt, updatedAt);
    }

    /**
     * 应用保单校验结果。
     * <p>
     * 只接受终态结果：{@code PENDING} 报文丢弃；旧批次与主状态非 {@code PROCESSING} 的迟到结果
     * 同样丢弃。子状态已终态的重复结果属于非法转换，抛异常。
     *
     * @return false 表示结果不可应用（非终态、批次失效或迟到），调用方丢弃即可，不属于异常
     */
    public boolean applyPolicyResult(ProcessBatchNo batchNo, PolicyStatus result) {
        Objects.requireNonNull(result, "policyStatus 不能为空");
        if (result == PolicyStatus.PENDING) {
            return false;
        }
        if (!currentBatchNo.equals(batchNo)) {
            return false;
        }
        if (policyStatus != PolicyStatus.PENDING) {
            throw new IllegalStateTransitionException("保单结果已终态，不可重复应用: " + policyStatus);
        }
        if (status != ApplicationStatus.PROCESSING) {
            return false;
        }
        this.policyStatus = result;
        evaluateAcceptance();
        this.updatedAt = LocalDateTime.now();
        return true;
    }

    /**
     * 应用影像处理结果。
     * <p>
     * 只接受终态结果：{@code PENDING} 报文丢弃；旧批次与主状态非 {@code PROCESSING} 的迟到结果
     * 同样丢弃。子状态已终态的重复结果属于非法转换，抛异常。
     *
     * @return false 表示结果不可应用（非终态、批次失效或迟到），调用方丢弃即可，不属于异常
     */
    public boolean applyImageResult(ProcessBatchNo batchNo, ImageStatus result) {
        Objects.requireNonNull(result, "imageStatus 不能为空");
        if (result == ImageStatus.PENDING) {
            return false;
        }
        if (!currentBatchNo.equals(batchNo)) {
            return false;
        }
        if (imageStatus != ImageStatus.PENDING) {
            throw new IllegalStateTransitionException("影像结果已终态，不可重复应用: " + imageStatus);
        }
        if (status != ApplicationStatus.PROCESSING) {
            return false;
        }
        this.imageStatus = result;
        evaluateAcceptance();
        this.updatedAt = LocalDateTime.now();
        return true;
    }

    /**
     * 审核系统发起问题件。
     */
    public void markIssuePending() {
        if (status != ApplicationStatus.PROCESSING
                && status != ApplicationStatus.ACCEPTED
                && status != ApplicationStatus.SUBMITTED) {
            throw new IllegalStateTransitionException("当前状态不可转为问题件待补充: " + status);
        }
        this.status = ApplicationStatus.ISSUE_PENDING;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 问题件处理后重新受理：签收号不变，换新批次，子状态全部重置。
     */
    public void reopen(ProcessBatchNo newBatchNo) {
        Objects.requireNonNull(newBatchNo, "newBatchNo 不能为空");
        if (status != ApplicationStatus.ISSUE_PENDING) {
            throw new IllegalStateTransitionException("仅问题件待补充的申请可重新受理，当前状态: " + status);
        }
        if (newBatchNo.equals(currentBatchNo)) {
            throw new IllegalArgumentException("重新受理必须使用新的批次号");
        }
        this.currentBatchNo = newBatchNo;
        this.policyStatus = PolicyStatus.PENDING;
        this.imageStatus = ImageStatus.PENDING;
        this.acceptanceStatus = AcceptanceStatus.PENDING;
        this.auditSubmitStatus = AuditSubmitStatus.PENDING;
        this.status = ApplicationStatus.PROCESSING;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 受理通过后提交内部审核系统。
     */
    public void markSubmitted() {
        if (status != ApplicationStatus.ACCEPTED || acceptanceStatus != AcceptanceStatus.ACCEPTED) {
            throw new IllegalStateTransitionException("仅受理通过的申请可提交审核，当前状态: " + status);
        }
        this.auditSubmitStatus = AuditSubmitStatus.SUBMITTED;
        this.status = ApplicationStatus.SUBMITTED;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 审核系统确认案件创建成功。
     */
    public void markCaseCreated() {
        if (status != ApplicationStatus.SUBMITTED) {
            throw new IllegalStateTransitionException("仅已提交审核的申请可关联案件，当前状态: " + status);
        }
        this.status = ApplicationStatus.CASE_CREATED;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 两个专业服务结果均为终态时才归并整体受理结果；任一失败即整体拒绝，不回退。
     */
    private void evaluateAcceptance() {
        if (!policyStatus.isTerminal() || !imageStatus.isTerminal()) {
            return;
        }
        boolean accepted = policyStatus.isSuccessful() && imageStatus.isSuccessful();
        this.acceptanceStatus = accepted ? AcceptanceStatus.ACCEPTED : AcceptanceStatus.REJECTED;
        this.status = accepted ? ApplicationStatus.ACCEPTED : ApplicationStatus.REJECTED;
    }

    public SignNo signNo() {
        return signNo;
    }

    public TenantId tenantId() {
        return tenantId;
    }

    public String tenantBizNo() {
        return tenantBizNo;
    }

    public ProcessBatchNo currentBatchNo() {
        return currentBatchNo;
    }

    public PolicyStatus policyStatus() {
        return policyStatus;
    }

    public ImageStatus imageStatus() {
        return imageStatus;
    }

    public AcceptanceStatus acceptanceStatus() {
        return acceptanceStatus;
    }

    public AuditSubmitStatus auditSubmitStatus() {
        return auditSubmitStatus;
    }

    public ApplicationStatus status() {
        return status;
    }

    public LocalDateTime createdAt() {
        return createdAt;
    }

    public LocalDateTime updatedAt() {
        return updatedAt;
    }
}
