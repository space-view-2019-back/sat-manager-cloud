package com.ht.cloud.service.impl;

import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RuleTypeConstant;
import com.ht.cloud.entity.BInstructionRule;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.InstructionValidateService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ParamValidateUtil;
import com.ht.cloud.utils.StringUtil;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class InstructionValidateServiceImpl implements InstructionValidateService {

	@Autowired
	private IRedisService redisService;

	@Override
	public String validateParamInfo(BParamData paramData, BInstructionRule instructionRule) {
		Integer ruleType = instructionRule.getRuleType();
		String ruleDesc = instructionRule.getRuleDesc();
		Double paramValue = paramData.getParamValue();
		
		switch (ruleType) {
		
			case RuleTypeConstant.THRESHOLD:// 判断阈值
				return validateThreshold(paramValue, ruleDesc);
	
			case RuleTypeConstant.DESC_NORMAL:// 判断正常值
				return validateNormalStatus(paramValue, ruleDesc);
	
			case RuleTypeConstant.DESC_ERROR:// 判断异常值
				return validateAbnormalStatus(paramValue, ruleDesc);
	
			case RuleTypeConstant.NO_CHANGE_OVER_TIME: // 判断随时间无变化
				return validateUnChanged(paramData);
	
			case RuleTypeConstant.DECREASE_WITH_TIME:// 判断随时间递减
				return validateDecrease(paramData);
	
			case RuleTypeConstant.INCREASE_WITH_TIME:// 判断随时间递增
				return validateIncrease(paramData);
	
			case RuleTypeConstant.MODULE_STACK: // 模加
				return validateModularAddition(paramData, ruleDesc);
				
			default:
				break;
		}
		return null;
	}
	
	/**
	 * 判断阈值
	 * @param paramValue 源码值
	 * @param ruleDesc 待解析的规则描述
	 * @return 校验正确，返回描述，校验失败 返回null
	 */
	private String validateThreshold(Double paramValue, String ruleDesc) {
		String[] values = ruleDesc.split(",");
        if(ParamValidateUtil.validateThreshold(paramValue, Double.valueOf(values[0]),
				Double.valueOf(values[1]))) {
        	return String.format(StringUtil.BRACKETS_FORMAT, ruleDesc);
        }
        log.error("判断阈值 出现错误。。。{}==>>{}",paramValue,ruleDesc);
        return null;
    }
	
	/**
	 * 判断正常值
	 * @param paramValue 源码值
	 * @param ruleDesc 待解析的规则描述
	 * @return 校验正确，返回描述，校验失败 返回null
	 */
	private String validateNormalStatus(Double paramValue, String ruleDesc) {
        if(ParamValidateUtil.validateNormalStatus(paramValue.longValue(), ruleDesc.split(","))) {
        	return String.format(StringUtil.BRACKETS_FORMAT, ruleDesc);
        }
        log.error("判断正常值 出现错误。。。{}==>>{}",paramValue,ruleDesc);
        return null;
    }
	
	/**
	 * 判断异常值
	 * @param paramValue 源码值
	 * @param ruleDesc 待解析的规则描述
	 * @return 校验正确，返回描述，校验失败 返回null
	 */
	private String validateAbnormalStatus(Double paramValue, String ruleDesc) {
        if(ParamValidateUtil.validateAbnormalStatus(paramValue.longValue(), ruleDesc.split(","))) {
        	return String.format(StringUtil.BRACKETS_FORMAT, ruleDesc);
        }
        log.error("判断异常值 出现错误。。。{}==>>{}",paramValue,ruleDesc);
        return null;
    }

	/**
	 * 判断模加
	 * @param paramValue 源码值
	 * @param ruleDesc 待解析的规则描述
	 * @return 校验正确，返回描述，校验失败 返回null
	 */
	private  String validateModularAddition(BParamData paramData, String ruleDesc) {
		String[] split = ruleDesc.split(",");
		Double newParaValue = getNewParamData(paramData.getParamId()).getParamValue();
		if(ParamValidateUtil.validateModularAddition(paramData.getParamValue().longValue(),newParaValue.longValue(), Long.valueOf(split[0]), Long.valueOf(split[2]))) {
			return StringUtil.ADD_STR+Long.valueOf(split[0]);
		}
		log.error("判断模加 出现错误。。。{} + {}==>>{} 【进制：{} 】", paramData.getParamValue().longValue(),Long.valueOf(split[0]), newParaValue.longValue(), Long.valueOf(split[2]));
		return null;
	}
	
	/**
	 * 判断随时间不变
	 * @param paramValue 源码值
	 * @param ruleDesc 待解析的规则描述
	 * @return 校验正确，返回描述，校验失败 返回null
	 */
	private String validateUnChanged(BParamData paramData) {
		Double newParaValue = getNewParamData(paramData.getParamId()).getParamValue();
		if(ParamValidateUtil.validateUnchanged(paramData.getParamValue(),newParaValue)) {
			return String.format(StringUtil.BRACKETS_FORMAT, newParaValue);
		}
		log.error("判断随时间不变 出现错误。。。{}==>>{}",paramData.getParamValue(),newParaValue);
		return null;
	}

	/**
	 * 判断随时间递增
	 * @param paramValue 源码值
	 * @param ruleDesc 待解析的规则描述
	 * @return 校验正确，返回描述，校验失败 返回null
	 */
	private String validateIncrease(BParamData paramData) {
		Double newParaValue = getNewParamData(paramData.getParamId()).getParamValue();
		if(ParamValidateUtil.validateIncrease(paramData.getParamValue(),newParaValue)) {
			return String.format(StringUtil.BRACKETS_FORMAT, paramData.getParamValue(),newParaValue);
		}
		log.error("判断随时间递增 出现错误。。。{}==>>{}",paramData.getParamValue(),newParaValue);
		return null;
	}

	/**
	 * 判断随时间递减
	 * @param paramValue 源码值
	 * @param ruleDesc 待解析的规则描述
	 * @return 校验正确，返回描述，校验失败 返回null
	 */
	private String validateDecrease(BParamData paramData) {
		Double newParaValue = getNewParamData(paramData.getParamId()).getParamValue();
		if(ParamValidateUtil.validateDecrease(paramData.getParamValue(),newParaValue)) {
			return String.format(StringUtil.BRACKETS_FORMAT, paramData.getParamValue(),newParaValue);
		}
		log.error("判断随时间递减 出现错误。。。{}==>>{}",paramData.getParamValue(),newParaValue);
		return null;
	}
	
	/**
	 * 获取缓存最新的paramData
	 * @param paramData
	 * @return
	 */
	@Override
	public BParamData getNewParamData(Long paramId) {
		// 获取最新值
		Object dbData = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID,String.valueOf(paramId));
		if(ObjectUtils.isEmpty(dbData)) {
			throw new RuntimeException("获取历史值错误 ==> "+paramId);
		}
		return JacksonUtil.parseObject(dbData.toString(),BParamData.class) ;
	}

    @Override
    public BParamData getHistoryParamData(Long telemetryPlanId, BParam param) {
        Object preParamData = redisService.hGet(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID,
            param.getId().toString());
        if (preParamData == null) {
            return null;
        }
        BParamData historyParamData = JacksonUtil.parseObject(preParamData.toString(), BParamData.class);
        if (historyParamData == null) {
            return null;
        }
        /*不需要与上一圈进行比较，历史圈次和当前圈次不一致，直接返回空*/
        if(!param.getIsCompareWithPrevious() && !telemetryPlanId.equals(historyParamData.getTelemetryPlanId())) {
            return null;
        }
        return historyParamData;
    }

}
