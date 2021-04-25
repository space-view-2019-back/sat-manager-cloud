package com.ht.cloud.service.impl;

import com.ht.cloud.entity.SCaretakerLogApproval;
import com.ht.cloud.entity.SLoadParamInfo;
import com.ht.cloud.dao.mapper.SLoadParamInfoMapper;
import com.ht.cloud.service.ISLoadParamInfoService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-09
 */
@Service
public class SLoadParamInfoServiceImpl extends ServiceImpl<SLoadParamInfoMapper, SLoadParamInfo> implements ISLoadParamInfoService {

	@Autowired
	SLoadParamInfoMapper loadParamInfoMapper;
	
	@Override
	public IPage<SCaretakerLogApproval> listWithDetailPaging(Page<SLoadParamInfo> pageInfo,
			LambdaQueryWrapper<SLoadParamInfo> queryWrapper) {
		return loadParamInfoMapper.listWithDetailPaging(pageInfo,queryWrapper);
	}

}
