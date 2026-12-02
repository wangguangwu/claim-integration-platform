package com.wangguangwu.claim.application.domain.model.application;

/**
 * 全平台唯一签收号。申请身份在问题件重受理后仍保持不变。
 *
 * @author wangguangwu
 */
public record SignNo(String value) {

    private static final int MAX_LENGTH = 64;

    public SignNo {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("signNo 不能为空");
        }
        value = value.strip();
        if (value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("signNo 长度不得超过 " + MAX_LENGTH);
        }
    }
}
