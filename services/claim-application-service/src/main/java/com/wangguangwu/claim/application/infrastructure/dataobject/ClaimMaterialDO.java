package com.wangguangwu.claim.application.infrastructure.dataobject;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * `claim_material` 表的数据对象。
 *
 * @author wangguangwu
 */
@Data
@TableName("claim_material")
public class ClaimMaterialDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String signNo;
    private String processBatchNo;
    private String materialType;
    private String materialUrl;
    private LocalDateTime createdAt;
}
