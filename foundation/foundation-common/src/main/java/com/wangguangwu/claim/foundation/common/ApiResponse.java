package com.wangguangwu.claim.foundation.common;

/**
 * 对外统一响应体：`code` 为业务码，与 HTTP 状态码分离。
 *
 * @param code    业务码
 * @param message 提示消息
 * @param data    业务数据，失败时为 {@code null}
 * @param <T>     数据类型
 * @author wangguangwu
 */
public record ApiResponse<T>(String code, String message, T data) {

    /**
     * 成功响应。
     *
     * @param data 业务数据
     * @param <T>  数据类型
     * @return 带数据的成功响应
     */
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(CommonErrorCode.OK.code(), CommonErrorCode.OK.message(), data);
    }

    /**
     * 失败响应，使用错误码自带的提示消息。
     *
     * @param errorCode 错误码
     * @param <T>       数据类型
     * @return 失败响应
     */
    public static <T> ApiResponse<T> fail(ErrorCode errorCode) {
        return fail(errorCode, errorCode.message());
    }

    /**
     * 失败响应，用更具体的消息覆盖错误码默认值。
     *
     * @param errorCode 错误码
     * @param message   具体消息
     * @param <T>       数据类型
     * @return 失败响应
     */
    public static <T> ApiResponse<T> fail(ErrorCode errorCode, String message) {
        return new ApiResponse<>(errorCode.code(), message, null);
    }
}
