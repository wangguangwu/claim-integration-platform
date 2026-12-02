package com.wangguangwu.claim.application.domain.model.application;

/**
 * 租户编码。全平台数据隔离的第一要素，缓存 key 与消息体都必须携带。
 *
 * @author wangguangwu
 */
public record TenantId(String value) {

    private static final int MAX_LENGTH = 64;

    public TenantId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("tenantCode 不能为空");
        }
        value = value.strip();
        if (value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("tenantCode 长度不得超过 " + MAX_LENGTH);
        }
    }
}
