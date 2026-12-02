package com.wangguangwu.claim.foundation.common;

import java.io.Serial;

/**
 * 带错误码的业务异常，由全局异常处理器统一转为 {@link ApiResponse}。
 *
 * @author wangguangwu
 */
public class BusinessException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient ErrorCode errorCode;

    /**
     * 使用错误码自带的提示消息。
     *
     * @param errorCode 错误码
     */
    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.message());
    }

    /**
     * 用更具体的消息覆盖错误码默认值。
     *
     * @param errorCode 错误码
     * @param message   具体消息
     */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    /**
     * 错误码，决定响应体的 `code` 与 HTTP 状态。
     *
     * @return 错误码
     */
    public ErrorCode errorCode() {
        return errorCode;
    }
}
