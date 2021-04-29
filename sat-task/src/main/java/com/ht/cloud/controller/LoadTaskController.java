package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import javax.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.LoadAttributeBo;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.SCaretakerPlanManaage;
import com.ht.cloud.entity.SLoadParamInfo;
import com.ht.cloud.entity.SLoadPlan;
import com.ht.cloud.entity.SLoadTask;
import com.ht.cloud.enums.ApprovalStatusEnum;
import com.ht.cloud.enums.DemandTypeEnum;
import com.ht.cloud.enums.ErrorResponseEnum;
import com.ht.cloud.enums.FunctionTypeEnum;
import com.ht.cloud.enums.LoadPlanAttributeEnum;
import com.ht.cloud.enums.LoadPlanStatusEnum;
import com.ht.cloud.enums.LoadTaskAttributeEnum;
import com.ht.cloud.enums.PlanTypeEnum;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISCaretakerPlanManaageService;
import com.ht.cloud.service.ISLoadParamInfoService;
import com.ht.cloud.service.ISLoadPlanService;
import com.ht.cloud.service.ISLoadTaskService;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.vo.SLoadPlanVo;
import com.ht.cloud.vo.SLoadTaskVo;



@RestController
@RequestMapping("/loadTask")
public class LoadTaskController {
	
	@Autowired
	private ISLoadTaskService loadTaskService;
	
	@Autowired
	private ISLoadPlanService loadPlanService;
	
	@Autowired
	private ISLoadParamInfoService loadParamInfoService;
	
	@Autowired
	private ISCaretakerPlanManaageService caretakerPlanManaageService;
	
	@Autowired
    private IRedisService redisService;
	
	/**
	 * 新增或添加载荷需求
	 * @return
	 */
	@RequestMapping(value = "/saveOrUpdate",method = {RequestMethod.POST,RequestMethod.GET})
	public CommonResponse<Object> saveOrUpdate(HttpServletRequest request,@RequestBody SLoadTaskVo data) {
		//参数合格校验
		if(ObjectUtils.isEmpty(data.getStartTime())
				|| ObjectUtils.isEmpty(data.getEndTime())
				|| null == PlanTypeEnum.getEnumByType(data.getPlanType())
				|| null == DemandTypeEnum.getEnumByType(data.getDemandType())
				|| ObjectUtils.isEmpty(data.getDemandLevel())
				|| ObjectUtils.isEmpty(data.getAttributeList())
				|| ObjectUtils.isEmpty(data.getSatelliteId())
				|| (!ObjectUtils.isEmpty(data.getId()) &&  data.getId() < 1)) {
			return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
		}
		
		List<LoadAttributeBo> attributeList = new ArrayList<>();
		//任务需求参数列表校验
		for (LoadAttributeBo vo : data.getAttributeList()) {
			LoadTaskAttributeEnum checkEnum = LoadTaskAttributeEnum.checkAttribute(vo.getCode(), PlanTypeEnum.REMOTE_SENSING_TASK.getType());
			if(StringUtils.isEmpty(vo.getValue())
					|| null == checkEnum) {
				return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
			}
			//描述没有校验，避免描述错误
			vo.setDesc(checkEnum.getDesc());
			attributeList.add(vo);
		}
		boolean isUpdate = !ObjectUtils.isEmpty(data.getId());
		//如果是更新，判断该数据是否可用更新
		if(isUpdate) {
			Integer count =  loadTaskService.lambdaQuery().eq(SLoadTask::getId, data.getId())
					.eq(SLoadTask::getPlanType, data.getPlanType())
					.eq(SLoadTask::getStatus,ApprovalStatusEnum.APPROVAL.getCode()).count();
			if(1== count) {
				return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
			}
		}
		
		Object satellite = redisService.get(String.format(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE_ID, data.getSatelliteId()));
		//卫星不存在
		if(null == satellite) {
			return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
		}
		SLoadTask etyInfo = new SLoadTask();
		etyInfo.setInsertTime(LocalDateTime.now());
		BeanUtils.copyProperties(data, etyInfo);
		
		//####创建人获取
		etyInfo.setInsertBy(AuthUtil.getUserInfo(request).getId());
		etyInfo.setInsertTime(LocalDateTime.now());
		etyInfo.setStatus(ApprovalStatusEnum.CONFIRM.getCode());
				
		loadTaskService.saveOrUpdate(etyInfo);
		//需求参数可能更改，删除重新插入
		loadParamInfoService.lambdaUpdate().eq(SLoadParamInfo::getLoadTaskId,etyInfo.getId())
			.eq(SLoadParamInfo::getPlanType,etyInfo.getPlanType())
			.eq(SLoadParamInfo::getFunctionType,FunctionTypeEnum.TASK.getCode()).remove();
		
		//批量新增需求参数消息
		List<SLoadParamInfo> paramList = new ArrayList<>();
		attributeList.forEach(attribute->{
			SLoadParamInfo ety = new SLoadParamInfo();
			ety.setLoadTaskId(etyInfo.getId());
			ety.setParamDesc(attribute.getDesc());
			ety.setParamValue(attribute.getValue());
			ety.setParamKey(attribute.getCode());
			ety.setPlanType(etyInfo.getPlanType());
			ety.setFunctionType(FunctionTypeEnum.TASK.getCode());
			paramList.add(ety);
		});
		loadParamInfoService.saveBatch(paramList);
		
		//如果是添加，自动分配具体的值班计划
		if(!isUpdate) {
			SCaretakerPlanManaage planInfo = new SCaretakerPlanManaage();
			planInfo.setPlanId(etyInfo.getId());
			planInfo.setPlanType(etyInfo.getPlanType());
			planInfo.setSatelliteId(etyInfo.getSatelliteId());
			caretakerPlanManaageService.autoAssignToCaretakerUser(planInfo);
		}
		return CommonResponse.success();
	}
	
	/**
	 * 确认需求是否纳入任务计划，
	 * 如果纳入计划，传具体的任务计划
	 * @param data SLoadPlan
	 * @return
	 */
	@RequestMapping(value = "/confirm",method = {RequestMethod.POST,RequestMethod.GET})
	public CommonResponse<Object> confirm(HttpServletRequest request,@RequestBody SLoadPlanVo data) {
		//参数合格校验
		if(ObjectUtils.isEmpty(data.getTaskId())
				|| (!ApprovalStatusEnum.APPROVAL.getCode().equals(data.getStatus())
						&& !ApprovalStatusEnum.REJECT.getCode().equals(data.getStatus()))) {
			return	CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
		}
		
		List<LoadAttributeBo> attributeList = new ArrayList<>();
		//同意需求，需要进行参数校验
		if(ApprovalStatusEnum.APPROVAL.getCode().equals(data.getStatus())) {
			if(ObjectUtils.isEmpty(data.getStartTime())
					|| ObjectUtils.isEmpty(data.getEndTime())) {
				return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
			}
			//任务计划参数列表校验
			for (LoadAttributeBo vo : data.getAttributeList()) {
				LoadPlanAttributeEnum checkEnum = LoadPlanAttributeEnum.checkAttribute(vo.getCode(), PlanTypeEnum.REMOTE_SENSING_TASK.getType());
				if(StringUtils.isEmpty(vo.getValue())
						|| null == checkEnum) {
					return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
				}
				//描述没有校验，避免描述错误
				vo.setDesc(checkEnum.getDesc());
				attributeList.add(vo);
			}
		}
		SLoadTask etyInfo =  loadTaskService.lambdaQuery().eq(SLoadTask::getId, data.getTaskId()).one();
		//错误ID
		if(ObjectUtils.isEmpty(etyInfo)) {
			return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
		}
		//避免需求重复确认
		if(!ApprovalStatusEnum.CONFIRM.getCode().equals(etyInfo.getStatus())) {
			return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
		}
		etyInfo.setStatus(data.getStatus());
		etyInfo.setUpdateBy(AuthUtil.getUserInfo(request).getId());
		etyInfo.setUpdateTime(LocalDateTime.now());
		SCaretakerPlanManaage planInfo = new SCaretakerPlanManaage();
		planInfo.setPlanId(etyInfo.getId());
		planInfo.setPlanType(etyInfo.getPlanType());
		planInfo.setSatelliteId(etyInfo.getSatelliteId());
		
		//同意需求，批量新增计划参数消息,并生成具体的需求计划
		if(ApprovalStatusEnum.APPROVAL.getCode().equals(data.getStatus())) {
			
			data.setStatus(LoadPlanStatusEnum.UN_START.getCode());
			
			//复制属性
			SLoadPlan ety = new SLoadPlan();
			ety.setInsertTime(LocalDateTime.now());
			BeanUtils.copyProperties(data, ety);
			ety.setPlanType(etyInfo.getPlanType());
			ety.setId(null);
			loadTaskService.saveOrUpdate(etyInfo);
			loadPlanService.saveOrUpdate(ety);
			//添加任务计划参数
			List<SLoadParamInfo> paramList = new ArrayList<>();
			attributeList.forEach(attribute->{
				SLoadParamInfo addEty = new SLoadParamInfo();
				addEty.setLoadTaskId(ety.getId());
				addEty.setParamDesc(attribute.getDesc());
				addEty.setParamValue(attribute.getValue());
				addEty.setParamKey(attribute.getCode());
				addEty.setPlanType(etyInfo.getPlanType());
				addEty.setFunctionType(FunctionTypeEnum.PLAN.getCode());
				paramList.add(addEty);
			});
			loadParamInfoService.saveBatch(paramList);
			//值班计划开始
			caretakerPlanManaageService.startPlan(planInfo);
			return CommonResponse.error(ErrorResponseEnum.VALIDATE_FAILED);
		}
		if(!StringUtils.isEmpty(data.getDescription())) {
			etyInfo.setDescription(data.getDescription());
		}
		//不同意值班计划流程结束
		loadTaskService.saveOrUpdate(etyInfo);
		String msg= "方案已被拒绝，详情请查看...";
		caretakerPlanManaageService.endPlan(planInfo,msg);
		return CommonResponse.success();
	}
}
