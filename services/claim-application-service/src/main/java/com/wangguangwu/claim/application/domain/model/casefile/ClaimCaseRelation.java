package com.wangguangwu.claim.application.domain.model.casefile;

import com.wangguangwu.claim.application.domain.model.application.SignNo;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 申请与内部审核案件的关联。案件号由审核系统生成，全平台唯一。
 *
 * @author wangguangwu
 */
public record ClaimCaseRelation(SignNo signNo, String caseId, LocalDateTime createdAt) {

    private static final int MAX_CASE_ID_LENGTH = 64;

    public ClaimCaseRelation {
        Objects.requireNonNull(signNo, "signNo 不能为空");
        if (caseId == null || caseId.isBlank()) {
            throw new IllegalArgumentException("caseId 不能为空");
        }
        if (caseId.length() > MAX_CASE_ID_LENGTH) {
            throw new IllegalArgumentException("caseId 长度不得超过 " + MAX_CASE_ID_LENGTH);
        }
        createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
    }

    public static ClaimCaseRelation bind(SignNo signNo, String caseId) {
        return new ClaimCaseRelation(signNo, caseId, LocalDateTime.now());
    }
}
