package com.wangguangwu.claim.application.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * `claim_application_version` 表的数据对象。
 *
 * @author wangguangwu
 */
@Data
@TableName("claim_application_version")
public class ClaimApplicationVersionDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String signNo;
    private String processBatchNo;
    private Integer versionNo;
    private String applicationData;
    private LocalDateTime createdAt;
}
