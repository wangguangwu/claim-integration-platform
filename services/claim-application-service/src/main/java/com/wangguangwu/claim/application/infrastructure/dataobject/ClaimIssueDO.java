package com.wangguangwu.claim.application.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * `claim_issue` 表的数据对象。
 *
 * @author wangguangwu
 */
@Data
@TableName("claim_issue")
public class ClaimIssueDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String issueNo;
    private String signNo;
    private String issueStatus;
    private String issueData;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
