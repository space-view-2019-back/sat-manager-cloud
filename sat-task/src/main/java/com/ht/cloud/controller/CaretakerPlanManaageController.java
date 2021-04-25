package com.ht.cloud.controller;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.SCaretakerPlanManaage;
import com.ht.cloud.enums.ErrorResponseEnum;
import com.ht.cloud.enums.PlanTypeEnum;
import com.ht.cloud.service.ISCaretakerPlanManaageService;

/**
 * 测控计划Controller
 */

@RestController
@RequestMapping("/caretakerPlanManaage")
public class CaretakerPlanManaageController {
	
	@Autowired
	private ISCaretakerPlanManaageService caretakerPlanManaageService;
	
	/**
	 * 根据任务类型，手动分配值班计划
	 * @param data
	 * @return
	 */
	@RequestMapping(value = "/assignCaretakerUser",method = {RequestMethod.POST,RequestMethod.GET})
	public CommonResponse<Object> assignCaretakerUser(@RequestBody SCaretakerPlanManaage data) {
		PlanTypeEnum planType = PlanTypeEnum.getEnumByType(data.getPlanType());
		if(ObjectUtils.isEmpty(planType)
				|| ObjectUtils.isEmpty(data.getPlanId())
				|| ObjectUtils.isEmpty(data.getSatelliteId())
				|| ObjectUtils.isEmpty(data.getCaretakerUserId())) {
			return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
		}
		boolean isSuccess = caretakerPlanManaageService.manuallyAssignToCaretakerUser(data);
		if(!isSuccess){
			return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
		}
		return CommonResponse.success();
	}
	
	/**
	 * 手动开始值班
	 * @param data
	 * @return
	 */
	@RequestMapping(value = "/startPlan",method = {RequestMethod.POST,RequestMethod.GET})
	public CommonResponse<Object> startPlan(@RequestBody SCaretakerPlanManaage data) {
		if(ObjectUtils.isEmpty(data.getPlanType())
				|| ObjectUtils.isEmpty(data.getPlanId())) {
			return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
		}
		boolean isSuccess = caretakerPlanManaageService.startPlan(data);
		if(!isSuccess){
			return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
		}
		return CommonResponse.success();
	}
	
	
	/**
	 * 手动值班结束
	 * @param data
	 * @return
	 */
	@RequestMapping(value = "/endPlan",method = {RequestMethod.POST,RequestMethod.GET})
	public CommonResponse<Object> endPlan(@RequestBody SCaretakerPlanManaage data) {
		if(ObjectUtils.isEmpty(data.getPlanType())
				|| ObjectUtils.isEmpty(data.getPlanId())) {
			return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
		}
		boolean isSuccess = caretakerPlanManaageService.endPlan(data,StringUtils.EMPTY);
		if(!isSuccess){
			return CommonResponse.error(ErrorResponseEnum.UPDATE_FAILED);
		}
		return CommonResponse.success();
	}
	
}
