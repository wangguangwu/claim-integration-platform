package com.wangguangwu.claim.application.domain.repository;

import com.wangguangwu.claim.application.domain.model.application.ProcessBatchNo;

/**
 * 受理批次号生成端口。每轮受理（含问题件重受理）生成一个新批次号。
 *
 * @author wangguangwu
 */
public interface ProcessBatchNoGenerator {

    ProcessBatchNo next();
}
