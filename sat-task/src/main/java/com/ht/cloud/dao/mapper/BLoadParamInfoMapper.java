package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.BCaretakerLogApproval;
import com.ht.cloud.entity.BLoadParamInfo;

import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-09
 */
public interface BLoadParamInfoMapper extends BaseMapper<BLoadParamInfo> {

	@Select("select * from b_load_param_info ${ew.customSqlSegment}")
	IPage<BCaretakerLogApproval> listWithDetailPaging(Page<BLoadParamInfo> pageInfo,
			LambdaQueryWrapper<BLoadParamInfo> queryWrapper);

}
