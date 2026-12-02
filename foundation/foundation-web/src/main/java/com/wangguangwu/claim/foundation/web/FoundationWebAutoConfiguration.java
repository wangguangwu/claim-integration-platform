package com.wangguangwu.claim.foundation.web;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

/**
 * Web 横切能力自动配置：引入 {@code foundation-web} 依赖即生效，不需要业务服务扫描本包。
 *
 * <p>服务可自行声明 {@link GlobalExceptionHandler} 子类覆盖默认实现。</p>
 *
 * @author wangguangwu
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class FoundationWebAutoConfiguration {

    /**
     * 注册统一异常处理器；已存在同类型 bean 时不覆盖。
     *
     * @return 全局异常处理器
     */
    @Bean
    @ConditionalOnMissingBean(GlobalExceptionHandler.class)
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }
}
