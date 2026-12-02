package com.wangguangwu.claim.application.domain.repository;

import com.wangguangwu.claim.application.domain.model.application.SignNo;
import com.wangguangwu.claim.application.domain.model.version.ApplicationVersion;

import java.util.Optional;

/**
 * 申请版本仓储：按签收号与批次追加版本快照。
 *
 * @author wangguangwu
 */
public interface ApplicationVersionRepository {

    int nextVersionNo(SignNo signNo);

    void insert(ApplicationVersion version);

    Optional<ApplicationVersion> findLatest(SignNo signNo);
}
