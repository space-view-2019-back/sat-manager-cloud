package com.ht.cloud.dao.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.SCaretakerPlanManaage;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
public interface SCaretakerPlanManaageMapper extends BaseMapper<SCaretakerPlanManaage> {
	
	Long queryMinPlanCountUserId(@Param("planType") Integer planType,@Param("roleId") Long roleId,@Param("startTime") LocalDateTime startTime,@Param("endTime") LocalDateTime endTime);

}
