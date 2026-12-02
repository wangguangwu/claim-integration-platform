package com.wangguangwu.claim.application.domain.exception;

/**
 * 状态机非法转换。映射为 HTTP 409。
 *
 * @author wangguangwu
 */
public class IllegalStateTransitionException extends RuntimeException {

    public IllegalStateTransitionException(String message) {
        super(message);
    }
}
