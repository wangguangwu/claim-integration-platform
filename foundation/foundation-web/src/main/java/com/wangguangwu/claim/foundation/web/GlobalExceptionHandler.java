package com.wangguangwu.claim.foundation.web;

import com.wangguangwu.claim.foundation.common.ApiResponse;
import com.wangguangwu.claim.foundation.common.BusinessException;
import com.wangguangwu.claim.foundation.common.CommonErrorCode;
import com.wangguangwu.claim.foundation.common.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Optional;

/**
 * 全局异常处理器：把业务异常、参数校验失败与未捕获异常统一成 {@code {code,message,data}}。
 *
 * <p>只处理与业务无关的通用异常；服务特有的异常由服务自己的 advice 处理，注册时优先级更高。</p>
 *
 * @author wangguangwu
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 业务异常：HTTP 状态与业务码都取自异常携带的错误码。
     *
     * @param ex 业务异常
     * @return 失败响应
     */
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException ex) {
        ErrorCode errorCode = ex.errorCode();
        return ResponseEntity.status(errorCode.httpStatus())
                .body(ApiResponse.fail(errorCode, ex.getMessage()));
    }

    /**
     * 非法参数：值对象与聚合的入参校验都抛该异常，统一映射 400。
     *
     * @param ex 非法参数异常
     * @return 失败响应
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.status(CommonErrorCode.PARAM_INVALID.httpStatus())
                .body(ApiResponse.fail(CommonErrorCode.PARAM_INVALID, ex.getMessage()));
    }

    /**
     * 请求体字段校验失败：取首个字段错误拼成可读消息。
     *
     * @param ex 校验异常
     * @return 失败响应
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
        String message = Optional.ofNullable(ex.getBindingResult().getFieldError())
                .map(this::describeFieldError)
                .orElse(CommonErrorCode.PARAM_INVALID.message());
        return ResponseEntity.status(CommonErrorCode.PARAM_INVALID.httpStatus())
                .body(ApiResponse.fail(CommonErrorCode.PARAM_INVALID, message));
    }

    /**
     * 请求头缺失或报文不可解析：属客户端错误，不按 500 处理。
     *
     * @param ex 请求异常
     * @return 失败响应
     */
    @ExceptionHandler({MissingRequestHeaderException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<ApiResponse<Void>> handleBadRequest(Exception ex) {
        return ResponseEntity.status(CommonErrorCode.PARAM_INVALID.httpStatus())
                .body(ApiResponse.fail(CommonErrorCode.PARAM_INVALID, ex.getMessage()));
    }

    /**
     * 兜底：记录堆栈，对外只暴露通用消息，避免泄漏内部细节。
     *
     * @param ex 未预期异常
     * @return 失败响应
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
        log.error("未处理异常", ex);
        return ResponseEntity.status(CommonErrorCode.INTERNAL_ERROR.httpStatus())
                .body(ApiResponse.fail(CommonErrorCode.INTERNAL_ERROR));
    }

    /**
     * 字段名与校验消息拼接为提示文本。
     *
     * @param fieldError 字段错误
     * @return 提示文本
     */
    private String describeFieldError(FieldError fieldError) {
        return fieldError.getField() + " " + fieldError.getDefaultMessage();
    }
}
