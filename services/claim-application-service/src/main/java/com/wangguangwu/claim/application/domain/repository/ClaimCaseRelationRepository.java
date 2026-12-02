package com.wangguangwu.claim.application.domain.repository;

import com.wangguangwu.claim.application.domain.model.application.SignNo;
import com.wangguangwu.claim.application.domain.model.casefile.ClaimCaseRelation;

import java.util.Optional;

/**
 * 申请与案件关联仓储。
 *
 * @author wangguangwu
 */
public interface ClaimCaseRelationRepository {

    Optional<ClaimCaseRelation> findBySignNo(SignNo signNo);

    void insert(ClaimCaseRelation relation);
}
