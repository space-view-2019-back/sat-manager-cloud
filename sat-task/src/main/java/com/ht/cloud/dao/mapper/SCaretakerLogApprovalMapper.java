package com.ht.cloud.dao.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.entity.SCaretakerLogApproval;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
public interface SCaretakerLogApprovalMapper extends BaseMapper<SCaretakerLogApproval> {
	
	@Select("select * from s_caretaker_log_approval ${ew.customSqlSegment}")
    IPage<SCaretakerLogApproval> listWithDetailPaging(Page<SCaretakerLogApproval> page, @Param(Constants.WRAPPER) LambdaQueryWrapper<SCaretakerLogApproval> wrapper);
}
