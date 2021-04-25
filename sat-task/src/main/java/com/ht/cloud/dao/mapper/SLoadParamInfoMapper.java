package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.SCaretakerLogApproval;
import com.ht.cloud.entity.SLoadParamInfo;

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
public interface SLoadParamInfoMapper extends BaseMapper<SLoadParamInfo> {

	@Select("select * from s_load_param_info ${ew.customSqlSegment}")
	IPage<SCaretakerLogApproval> listWithDetailPaging(Page<SLoadParamInfo> pageInfo,
			LambdaQueryWrapper<SLoadParamInfo> queryWrapper);

}
