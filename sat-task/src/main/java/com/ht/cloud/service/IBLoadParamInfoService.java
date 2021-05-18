package com.ht.cloud.service;

import com.ht.cloud.entity.BCaretakerLogApproval;
import com.ht.cloud.entity.BLoadParamInfo;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-09
 */
public interface IBLoadParamInfoService extends IService<BLoadParamInfo> {

	IPage<BCaretakerLogApproval> listWithDetailPaging(Page<BLoadParamInfo> pageInfo,
			LambdaQueryWrapper<BLoadParamInfo> queryWrapper);

}
