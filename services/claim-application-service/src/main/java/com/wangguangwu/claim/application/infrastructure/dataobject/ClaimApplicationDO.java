package com.wangguangwu.claim.application.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * `claim_application` 表的数据对象。
 *
 * @author wangguangwu
 */
@Data
@TableName("claim_application")
public class ClaimApplicationDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String signNo;
    private String tenantCode;
    private String tenantBizNo;
    private String currentProcessBatchNo;
    private String policyStatus;
    private String imageStatus;
    private String acceptanceStatus;
    private String auditSubmitStatus;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
