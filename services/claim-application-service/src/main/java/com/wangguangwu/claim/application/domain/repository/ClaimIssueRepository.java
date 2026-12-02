package com.wangguangwu.claim.application.domain.repository;

import com.wangguangwu.claim.application.domain.model.application.SignNo;
import com.wangguangwu.claim.application.domain.model.issue.ClaimIssue;

import java.util.List;
import java.util.Optional;

/**
 * 问题件仓储。
 *
 * @author wangguangwu
 */
public interface ClaimIssueRepository {

    Optional<ClaimIssue> findByIssueNo(String issueNo);

    List<ClaimIssue> findBySignNo(SignNo signNo);

    void insert(ClaimIssue issue);
}
