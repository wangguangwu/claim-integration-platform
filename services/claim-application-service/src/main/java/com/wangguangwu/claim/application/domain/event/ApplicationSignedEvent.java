package com.wangguangwu.claim.application.domain.event;

import com.wangguangwu.claim.application.domain.model.application.ProcessBatchNo;
import com.wangguangwu.claim.application.domain.model.application.SignNo;
import com.wangguangwu.claim.application.domain.model.application.TenantId;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * 申请签收事件。下游保单、影像服务据此开启各自处理。
 *
 * @author wangguangwu
 */
public record ApplicationSignedEvent(String eventId,
                                     TenantId tenantId,
                                     SignNo signNo,
                                     ProcessBatchNo processBatchNo,
                                     LocalDateTime occurredAt) {

    public ApplicationSignedEvent {
        Objects.requireNonNull(eventId, "eventId 不能为空");
        Objects.requireNonNull(tenantId, "tenantId 不能为空");
        Objects.requireNonNull(signNo, "signNo 不能为空");
        Objects.requireNonNull(processBatchNo, "processBatchNo 不能为空");
        occurredAt = occurredAt == null ? LocalDateTime.now() : occurredAt;
    }

    public static ApplicationSignedEvent of(TenantId tenantId, SignNo signNo, ProcessBatchNo processBatchNo) {
        return new ApplicationSignedEvent(UUID.randomUUID().toString(), tenantId, signNo, processBatchNo,
                LocalDateTime.now());
    }
}
