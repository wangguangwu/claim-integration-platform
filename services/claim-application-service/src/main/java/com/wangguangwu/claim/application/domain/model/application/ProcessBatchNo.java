package com.wangguangwu.claim.application.domain.model.application;

/**
 * 受理批次号。每轮受理重新生成，用于隔离异步处理结果的归属。
 *
 * @author wangguangwu
 */
public record ProcessBatchNo(String value) {

    private static final int MAX_LENGTH = 64;

    public ProcessBatchNo {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("processBatchNo 不能为空");
        }
        value = value.strip();
        if (value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("processBatchNo 长度不得超过 " + MAX_LENGTH);
        }
    }
}
