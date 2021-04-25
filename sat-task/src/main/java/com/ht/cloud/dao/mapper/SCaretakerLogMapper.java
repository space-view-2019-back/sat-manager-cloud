package com.ht.cloud.dao.mapper;

import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.SCaretakerLog;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
public interface SCaretakerLogMapper extends BaseMapper<SCaretakerLog> {

	Long logCount(@Param("planId") Long planId,  @Param("planType") Integer planType);

}
