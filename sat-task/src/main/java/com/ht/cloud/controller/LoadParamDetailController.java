package com.ht.cloud.controller;

import java.util.List;

import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BLoadParamInfo;
import com.ht.cloud.enums.FunctionTypeEnum;
import com.ht.cloud.enums.LoadPlanAttributeEnum;
import com.ht.cloud.enums.LoadTaskAttributeEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.service.IBLoadParamInfoService;


@RestController
@RequestMapping("/loadParamInfo")
public class LoadParamDetailController {
	
	@Autowired
	private IBLoadParamInfoService 	loadParamInfoService;
	
	/**
	 * 获取任务需求需要填写的属性
	 * @return
	 */
	@RequestMapping(value = "/taskAttributeList",method = {RequestMethod.POST,RequestMethod.GET})
	public CommonResponse<Object> taskAttributeList(@RequestParam("planType") Integer planType) {
		if(null == TaskTypeEnum.getEnumByType(planType)) {
			return CommonResponse.validateError("planType错误！");
		}
		return CommonResponse.success(LoadTaskAttributeEnum.getEnumByType(planType));
	}

	
	/**
	 * 获取任务需求需要填写的属性
	 * @return
	 */
	@RequestMapping(value = "/planAttributeList",method = {RequestMethod.POST,RequestMethod.GET})
	public CommonResponse<Object> planAttributeList(@RequestParam("planType") Integer planType) {
		if(null == TaskTypeEnum.getEnumByType(planType)) {
			return  CommonResponse.validateError("planType错误！");
		}
		return CommonResponse.success(LoadPlanAttributeEnum.getEnumByType(planType));
	}
	
	/**
	 * 获取填写的任务需求属性
	 * @return
	 */
	@RequestMapping(value = "/taskList",method = {RequestMethod.POST,RequestMethod.GET})
	public CommonResponse<Object> taskList(@RequestParam("planType") Integer planType
			,@RequestParam("id") Long id) {
		if(ObjectUtils.isEmpty(id)) {
			return CommonResponse.validateError("id不能为空！");
		}
		if(null == TaskTypeEnum.getEnumByType(planType)) {
			return CommonResponse.validateError("planType错误！");
		}
		List<BLoadParamInfo> queryList = loadParamInfoService.lambdaQuery()
				.eq(BLoadParamInfo::getLoadTaskId, Long.valueOf(id))
				.eq(BLoadParamInfo::getPlanType, Integer.valueOf(planType))
				.eq(BLoadParamInfo::getFunctionType, FunctionTypeEnum.TASK.getCode()).list();
		return CommonResponse.success(queryList);
	}
	
	
	/**
	 * 获取填写的任务计划属性
	 * @return
	 */
	@RequestMapping(value = "/planList",method = {RequestMethod.POST,RequestMethod.GET})
	public CommonResponse<Object> list(@RequestParam("planType") Integer planType
			,@RequestParam("id") Long id) {
		if(ObjectUtils.isEmpty(id)) {
			return CommonResponse.validateError("id不能为空！");
		}
		if(null == TaskTypeEnum.getEnumByType(planType)) {
			return CommonResponse.validateError("planType错误！");
		}
		List<BLoadParamInfo> queryList = loadParamInfoService.lambdaQuery()
				.eq(BLoadParamInfo::getLoadTaskId, Long.valueOf(id))
				.eq(BLoadParamInfo::getPlanType, Integer.valueOf(planType))
				.eq(BLoadParamInfo::getFunctionType, FunctionTypeEnum.PLAN.getCode()).list();
		return CommonResponse.success(queryList);
	}
	
}
