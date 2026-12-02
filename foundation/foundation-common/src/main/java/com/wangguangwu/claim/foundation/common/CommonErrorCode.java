package com.wangguangwu.claim.foundation.common;

/**
 * 全局通用错误码：只放与业务无关的码，业务码由各服务自己的枚举实现 {@link ErrorCode}。
 *
 * @author wangguangwu
 */
public enum CommonErrorCode implements ErrorCode {

    OK("success", 200),
    PARAM_INVALID("请求参数不合法", 400),
    INTERNAL_ERROR("服务内部错误", 500);

    private final String message;
    private final int httpStatus;

    CommonErrorCode(String message, int httpStatus) {
        this.message = message;
        this.httpStatus = httpStatus;
    }

    /**
     * 业务码取枚举名，与响应体 `code` 字段一致。
     *
     * @return 业务码
     */
    @Override
    public String code() {
        return name();
    }

    @Override
    public String message() {
        return message;
    }

    @Override
    public int httpStatus() {
        return httpStatus;
    }
}
