package com.wangguangwu.claim.application.domain.repository;

import com.wangguangwu.claim.application.domain.model.application.ClaimApplication;
import com.wangguangwu.claim.application.domain.model.application.ImageStatus;
import com.wangguangwu.claim.application.domain.model.application.PolicyStatus;
import com.wangguangwu.claim.application.domain.model.application.SignNo;
import com.wangguangwu.claim.application.domain.model.application.TenantId;

import java.util.Optional;

/**
 * 理赔申请聚合仓储：按签收号读取、按租户与批次更新。
 *
 * @author wangguangwu
 */
public interface ClaimApplicationRepository {

    Optional<ClaimApplication> findByTenantAndSignNo(TenantId tenantId, SignNo signNo);

    Optional<ClaimApplication> findByTenantAndBizNo(TenantId tenantId, String tenantBizNo);

    void insert(ClaimApplication application);

    /**
     * 条件更新：只有「签收号 + 租户 + 当前批次 + 结果字段原值」全部匹配才写入，
     * 用于隔离并发结果与旧批次结果。
     *
     * @return false 表示前置条件已不满足，调用方应丢弃本次更新
     */
    boolean updateState(ClaimApplication application,
                        PolicyStatus expectedPolicyStatus,
                        ImageStatus expectedImageStatus);
}
