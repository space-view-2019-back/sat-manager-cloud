package com.ht.cloud.service.impl;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SCaretakerLogApprovalMapper;
import com.ht.cloud.entity.SCaretakerLogApproval;
import com.ht.cloud.enums.ApprovalStatusEnum;
import com.ht.cloud.service.ISCaretakerLogApprovalService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
@Service
public class SCaretakerLogApprovalServiceImpl extends ServiceImpl<SCaretakerLogApprovalMapper, SCaretakerLogApproval> implements ISCaretakerLogApprovalService {

	 @Autowired
	 SCaretakerLogApprovalMapper caretakerLogApprovalMapper;

	@Override
	public IPage<SCaretakerLogApproval> listWithDetailPaging(Page<SCaretakerLogApproval> page,
			LambdaQueryWrapper<SCaretakerLogApproval> wrapper) {
		return caretakerLogApprovalMapper.listWithDetailPaging(page, wrapper);
	}

	@Override
	public void generateApprovalInfo(Long caretakerPlanId ) {
		SCaretakerLogApproval addEty  = new SCaretakerLogApproval();
		addEty.setCaretakerPlanId(caretakerPlanId);
		addEty.setInsertTime(LocalDateTime.now());
		addEty.setApprovalStatus(ApprovalStatusEnum.CONFIRM.getCode());
		caretakerLogApprovalMapper.insert(addEty);
	}
	 
}
