package com.wangguangwu.claim.application.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wangguangwu.claim.application.infrastructure.dataobject.ClaimCaseRelationDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * `claim_case_relation` 表的数据访问接口。
 *
 * @author wangguangwu
 */
@Mapper
public interface ClaimCaseRelationMapper extends BaseMapper<ClaimCaseRelationDO> {
}
