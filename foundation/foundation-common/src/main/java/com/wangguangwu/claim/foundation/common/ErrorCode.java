package com.wangguangwu.claim.foundation.common;

/**
 * 错误码契约：业务码、对外消息与 HTTP 状态码三者绑定。
 *
 * <p>各服务用自己的枚举实现本接口扩展业务码，公共处理只依赖该接口，不为新增错误码改动框架代码。</p>
 *
 * @author wangguangwu
 */
public interface ErrorCode {

    /**
     * 业务码，写入响应体 `code` 字段，前端按此分支。
     *
     * @return 业务码
     */
    String code();

    /**
     * 默认提示消息，调用方可覆盖为更具体的描述。
     *
     * @return 默认消息
     */
    String message();

    /**
     * 对应的 HTTP 状态码。
     *
     * @return HTTP 状态码
     */
    int httpStatus();
}
