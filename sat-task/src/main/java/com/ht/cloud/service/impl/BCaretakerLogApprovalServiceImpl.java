package com.ht.cloud.service.impl;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BCaretakerLogApprovalMapper;
import com.ht.cloud.entity.BCaretakerLogApproval;
import com.ht.cloud.enums.ApprovalStatusEnum;
import com.ht.cloud.service.IBCaretakerLogApprovalService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
@Service
public class BCaretakerLogApprovalServiceImpl extends ServiceImpl<BCaretakerLogApprovalMapper, BCaretakerLogApproval> implements IBCaretakerLogApprovalService {

	 @Autowired
	 BCaretakerLogApprovalMapper caretakerLogApprovalMapper;

	@Override
	public IPage<BCaretakerLogApproval> listWithDetailPaging(Page<BCaretakerLogApproval> page,
			LambdaQueryWrapper<BCaretakerLogApproval> wrapper) {
		return caretakerLogApprovalMapper.listWithDetailPaging(page, wrapper);
	}

	@Override
	public void generateApprovalInfo(Long caretakerPlanId ) {
		BCaretakerLogApproval addEty  = new BCaretakerLogApproval();
		addEty.setCaretakerPlanId(caretakerPlanId);
		addEty.setInsertTime(LocalDateTime.now());
		addEty.setApprovalStatus(ApprovalStatusEnum.CONFIRM.getCode());
		caretakerLogApprovalMapper.insert(addEty);
	}
	 
}
