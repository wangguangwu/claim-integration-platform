package com.wangguangwu.claim.application.domain.model.application;

import com.wangguangwu.claim.application.domain.exception.IllegalStateTransitionException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 受理结果状态守卫：迟到、非终态与重复结果不得改写申请状态。
 *
 * @author wangguangwu
 */
class ClaimApplicationStateGuardTest {

    private static final SignNo SIGN_NO = new SignNo("SN202612020001");
    private static final TenantId TENANT_ID = new TenantId("T001");
    private static final ProcessBatchNo BATCH_NO = new ProcessBatchNo("PB202612020001");

    /**
     * 问题件挂起后，同批次影像结果迟到时必须丢弃，不刷新更新时间。
     */
    @Test
    void lateImageResultMustNotOverwriteIssuePending() {
        ClaimApplication application = newSignedApplication();
        assertTrue(application.applyPolicyResult(BATCH_NO, PolicyStatus.PASSED));
        application.markIssuePending();
        LocalDateTime updatedAt = application.updatedAt();

        assertFalse(application.applyImageResult(BATCH_NO, ImageStatus.COMPLETED));

        assertEquals(ApplicationStatus.ISSUE_PENDING, application.status());
        assertEquals(AcceptanceStatus.PENDING, application.acceptanceStatus());
        assertEquals(ImageStatus.PENDING, application.imageStatus());
        assertEquals(updatedAt, application.updatedAt());
    }

    /**
     * 子状态已终态的重复结果仍按非法转换抛异常。
     */
    @Test
    void duplicateTerminalResultMustThrow() {
        ClaimApplication application = newSignedApplication();
        assertTrue(application.applyPolicyResult(BATCH_NO, PolicyStatus.PASSED));
        assertTrue(application.applyImageResult(BATCH_NO, ImageStatus.COMPLETED));
        assertEquals(ApplicationStatus.ACCEPTED, application.status());

        assertThrows(IllegalStateTransitionException.class,
                () -> application.applyPolicyResult(BATCH_NO, PolicyStatus.PASSED));
    }

    /**
     * 问题件挂起不改变子状态终态判定：重复的已终态结果仍抛异常。
     */
    @Test
    void duplicateTerminalResultAfterIssuePendingMustThrow() {
        ClaimApplication application = newSignedApplication();
        assertTrue(application.applyPolicyResult(BATCH_NO, PolicyStatus.PASSED));
        application.markIssuePending();

        assertThrows(IllegalStateTransitionException.class,
                () -> application.applyPolicyResult(BATCH_NO, PolicyStatus.PASSED));
    }

    /**
     * PENDING 不是有效处理结果，丢弃且不刷新更新时间。
     */
    @Test
    void pendingResultMustBeDiscarded() {
        ClaimApplication application = newSignedApplication();
        LocalDateTime updatedAt = application.updatedAt();

        assertFalse(application.applyPolicyResult(BATCH_NO, PolicyStatus.PENDING));

        assertEquals(PolicyStatus.PENDING, application.policyStatus());
        assertEquals(updatedAt, application.updatedAt());
    }

    /**
     * 旧批次结果沿用批次隔离规则，直接丢弃。
     */
    @Test
    void staleBatchResultMustBeDiscarded() {
        ClaimApplication application = newSignedApplication();
        LocalDateTime updatedAt = application.updatedAt();

        assertFalse(application.applyPolicyResult(new ProcessBatchNo("PB_OLD"), PolicyStatus.PASSED));

        assertEquals(PolicyStatus.PENDING, application.policyStatus());
        assertEquals(updatedAt, application.updatedAt());
    }

    /**
     * 构造刚签收的申请：主状态 PROCESSING，两个子状态均 PENDING。
     *
     * @return 新签收的申请
     */
    private ClaimApplication newSignedApplication() {
        return ClaimApplication.sign(SIGN_NO, TENANT_ID, "B20261202001", BATCH_NO);
    }
}
