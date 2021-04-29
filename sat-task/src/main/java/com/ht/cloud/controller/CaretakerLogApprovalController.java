package com.ht.cloud.controller;

import java.time.LocalDateTime;

import javax.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.SCaretakerLog;
import com.ht.cloud.entity.SCaretakerLogApproval;
import com.ht.cloud.enums.ApprovalStatusEnum;
import com.ht.cloud.service.ISCaretakerLogApprovalService;
import com.ht.cloud.service.ISCaretakerLogService;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;

@RestController
@RequestMapping("/caretakerLogApproval")
public class CaretakerLogApprovalController {
	
	@Autowired
	private ISCaretakerLogApprovalService caretakerLogApprovalService;
	
	@Autowired
	private ISCaretakerLogService 	caretakerLogService;
	
	/**
	 * 值班日志审批列表
	 * @param condition
	 * @param page
	 * @return
	 */
	@RequestMapping(value = "/list",method = {RequestMethod.POST,RequestMethod.GET})
	@SuppressWarnings("unchecked")
	public CommonResponse<IPage<SCaretakerLogApproval>> list(String condition,String page) {
		Page<SCaretakerLogApproval> pageInfo = JacksonUtil.parseObject(page, Page.class);
		LambdaQueryWrapper<SCaretakerLogApproval> queryWrapper = Wrappers.lambdaQuery();
		if(!StringUtils.isEmpty(condition)) {
			SCaretakerLogApproval queryInfo = JacksonUtil.parseObject(condition, SCaretakerLogApproval.class);
			LocalDateTime[] timeRange = queryInfo.getTimeRange();
			queryWrapper.eq(null != queryInfo.getCaretakerPlanId(),SCaretakerLogApproval::getCaretakerPlanId, queryInfo.getCaretakerPlanId())
			 .between(timeRange != null && timeRange.length == 2, SCaretakerLogApproval::getInsertTime
             , timeRange == null ? null : timeRange[0], timeRange == null ? null : timeRange[1]);
		}
		queryWrapper.orderByDesc(SCaretakerLogApproval::getInsertTime);
		IPage<SCaretakerLogApproval> queryList = caretakerLogApprovalService.listWithDetailPaging(pageInfo, queryWrapper);
		queryList.getRecords().forEach(item -> {
			item.setCaretakerLogList(caretakerLogService.lambdaQuery().eq(SCaretakerLog::getCaretakerPlanId,item.getCaretakerPlanId()).orderByDesc(SCaretakerLog::getInsertTime).list());
        });
		return CommonResponse.success(queryList);
	}
	
	/**
	 * 审批值班日志
	 * @param log
	 * @return
	 */
	@RequestMapping(value = "/approval",method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Object> approval(HttpServletRequest request,@RequestBody SCaretakerLogApproval log) {
		if(!ApprovalStatusEnum.REJECT.getCode().equals(log.getApprovalStatus())
				&& !ApprovalStatusEnum.APPROVAL.getCode().equals(log.getApprovalStatus())) {
			return CommonResponse.validateError("approvalStatus错误！");
		}
		//获取当前登录用户，并更新
		boolean updateSuccess = caretakerLogApprovalService.lambdaUpdate()
				.eq(SCaretakerLogApproval::getId, log.getId())
				.eq(SCaretakerLogApproval::getApprovalStatus,ApprovalStatusEnum.CONFIRM.getCode())
				.set(SCaretakerLogApproval::getApprovalTime, LocalDateTime.now())
				.set(SCaretakerLogApproval::getApprovalUserId,AuthUtil.getUserInfo(request).getId())
				.set(SCaretakerLogApproval::getApprovalStatus,log.getApprovalStatus())
				.set(!StringUtils.isEmpty(log.getApprovalReply()),SCaretakerLogApproval::getApprovalReply,log.getApprovalReply())
				.update();
		if(!updateSuccess) {
			return CommonResponse.validateError("该数据不能修改");
		}
		//更新成功，标记日志不可再更新
		caretakerLogService.lambdaUpdate()
			.eq(SCaretakerLog::getCaretakerPlanId, log.getId())
			.eq(SCaretakerLog::getFlag,0)
			.set(SCaretakerLog::getFlag,1)
			.update();
		return CommonResponse.success();
	}
	
}
