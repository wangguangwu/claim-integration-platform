package com.wangguangwu.claim.application.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wangguangwu.claim.application.infrastructure.dataobject.ClaimIssueDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * `claim_issue` 表的数据访问接口。
 *
 * @author wangguangwu
 */
@Mapper
public interface ClaimIssueMapper extends BaseMapper<ClaimIssueDO> {
}
