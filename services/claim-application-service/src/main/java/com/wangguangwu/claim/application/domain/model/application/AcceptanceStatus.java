package com.wangguangwu.claim.application.domain.model.application;

/**
 * 当前批次整体受理结果，由保单与影像两个结果归并得出。
 *
 * @author wangguangwu
 */
public enum AcceptanceStatus {

    PENDING,
    ACCEPTED,
    REJECTED
}
