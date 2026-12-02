package com.wangguangwu.claim.application.domain.model.material;

/**
 * 申请材料。取值由租户协议决定，服务不内置枚举，只做基本约束。
 *
 * @author wangguangwu
 */
public record ClaimMaterial(String materialType, String materialUrl) {

    private static final int MAX_TYPE_LENGTH = 64;
    private static final int MAX_URL_LENGTH = 1024;

    public ClaimMaterial {
        if (materialType == null || materialType.isBlank()) {
            throw new IllegalArgumentException("materialType 不能为空");
        }
        if (materialType.length() > MAX_TYPE_LENGTH) {
            throw new IllegalArgumentException("materialType 长度不得超过 " + MAX_TYPE_LENGTH);
        }
        if (materialUrl == null || materialUrl.isBlank()) {
            throw new IllegalArgumentException("materialUrl 不能为空");
        }
        if (materialUrl.length() > MAX_URL_LENGTH) {
            throw new IllegalArgumentException("materialUrl 长度不得超过 " + MAX_URL_LENGTH);
        }
    }
}
