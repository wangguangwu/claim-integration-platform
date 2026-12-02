package com.wangguangwu.claim.application.domain.model.version;

/**
 * 申请数据快照。保持为不透明 JSON 报文：字段结构由租户协议决定，领域层不解析。
 *
 * @author wangguangwu
 */
public record ApplicationSnapshot(String json) {

    public ApplicationSnapshot {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("applicationData 不能为空");
        }
    }
}
