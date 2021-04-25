package com.ht.cloud.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.SCaretakerLogApproval;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
public interface ISCaretakerLogApprovalService extends IService<SCaretakerLogApproval> {
	
	IPage<SCaretakerLogApproval> listWithDetailPaging(Page<SCaretakerLogApproval> page, LambdaQueryWrapper<SCaretakerLogApproval> wrapper);

	void generateApprovalInfo(Long caretakerPlanId );
}
