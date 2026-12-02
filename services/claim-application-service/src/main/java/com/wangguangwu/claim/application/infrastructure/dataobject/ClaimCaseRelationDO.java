package com.wangguangwu.claim.application.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * `claim_case_relation` 表的数据对象。
 *
 * @author wangguangwu
 */
@Data
@TableName("claim_case_relation")
public class ClaimCaseRelationDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String signNo;
    private String caseId;
    private LocalDateTime createdAt;
}
