package com.ht.cloud.service.impl;

import com.ht.cloud.entity.BCaretakerLogApproval;
import com.ht.cloud.entity.BLoadParamInfo;
import com.ht.cloud.dao.mapper.BLoadParamInfoMapper;
import com.ht.cloud.service.IBLoadParamInfoService;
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
public class BLoadParamInfoServiceImpl extends ServiceImpl<BLoadParamInfoMapper, BLoadParamInfo> implements IBLoadParamInfoService {

	@Autowired
	BLoadParamInfoMapper loadParamInfoMapper;
	
	@Override
	public IPage<BCaretakerLogApproval> listWithDetailPaging(Page<BLoadParamInfo> pageInfo,
			LambdaQueryWrapper<BLoadParamInfo> queryWrapper) {
		return loadParamInfoMapper.listWithDetailPaging(pageInfo,queryWrapper);
	}

}
