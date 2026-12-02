package com.wangguangwu.claim.application.domain.repository;

import com.wangguangwu.claim.application.domain.model.application.SignNo;

/**
 * 签收号生成端口。唯一性最终由数据库唯一索引保证，生成器只负责给候选值。
 *
 * @author wangguangwu
 */
public interface SignNoGenerator {

    SignNo next();
}
