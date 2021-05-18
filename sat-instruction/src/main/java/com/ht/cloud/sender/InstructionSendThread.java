package com.ht.cloud.sender;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.constant.RuleTypeConstant;
import com.ht.cloud.entity.BInstructionRule;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.enums.InsInsertTypeEnum;
import com.ht.cloud.enums.InstructionStageTypeEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StringUtil;
import com.ht.cloud.utils.ThreadUtil;
import com.ht.cloud.vo.InstructionMessageVo;
import com.ht.cloud.vo.InstructionParamVo;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-04-25
 **/

@Slf4j
public class InstructionSendThread extends Thread {
	/**
	 * 线程锁
	 */
	private final Object lock = new Object();

	/**
	 * 数据体
	 */
	private InstructionDataMessage instructionData;

	/**
	 * 暂停标志
	 */
	private volatile Boolean isSuspend = false;

	/**
	 * 中止标志
	 */
	private volatile Boolean isStop = false;
	
	/**
	 * 休眠时间
	 */
	private final Long sleepMillis = 500L;
	
	/**
	 * 后判出现异常情况的休眠时间
	 */
	private final Long errorSleepMillis = 300L; 
	
	/**
	 * 当前圈次指令
	 */
	private RTelemetryPlanInstruction currInstruction;
	/**
	 * 待发送的指令List
	 */
	private volatile LinkedList<RTelemetryPlanInstruction> instructionList = new LinkedList<>();
	
	/**
	 * 参数MAP
	 */
	private Map<Object, Object> paramMap;
	
	public InstructionSendThread(InstructionDataMessage data) {
		this.instructionData = data;
		setName(this.instructionData.getSatelliteName());
		log.info("{}指令发送线程已创建！", getName());
	}

	@Override
	public void run() {
		while (true) {
			/* 暂停线程 */
			if (!this.isStop && this.isSuspend) {
				log.info("插入暂停命令....");
				this.onSuspend();
			}
			/* 执行线程内容 */
			this.onRunning();
			/* 中止线程 */
			if (this.isStop) {
				log.info("{}指令发送线程，已结束！", getName());
				break;
			}
			/* 一段时间执行一次 */
			ThreadUtil.safeSleep(sleepMillis);
		}
	}

	private void initInstructionList() {
		log.info("{} 初始化上注指令列表", getName());
		if (ObjectUtils.isEmpty(instructionData.getTelemetryPlanId())) {
			log.error("{} 上注指令的遥测圈次id 为空！中止线程继续运行", getName());
			stopThread();
			return ;
		}
		/* 获取当前圈次指令 */
		List<RTelemetryPlanInstruction> insList = ServiceUtil.util.telemetryPlanInstructionService
				.lambdaQuery().eq(RTelemetryPlanInstruction::getTelemetryPlanId, instructionData.getTelemetryPlanId())
				.ne(RTelemetryPlanInstruction::getSendStatus, InstructionStatusEnum.HANDLE_SUCCESS.getStatus())
				.orderByAsc(RTelemetryPlanInstruction::getSort).list();
		//首次初始化需要推送
		if (!insList.isEmpty()
				&& ObjectUtils.isEmpty(instructionList)) {
			List<InstructionMessageVo> dataList = new ArrayList<>();
			insList.forEach(instruction ->{
				InstructionMessageVo sendData = new InstructionMessageVo();
				//深copy 避免影响当前实体
				BeanUtils.copyProperties(instruction, sendData);
				dataList.add(sendData);
			});
			//把当前列表推通过MQ ，推给用户
			WebSocketMessage msg = new WebSocketMessage(WebSocketPushEnum.INSTRUCTION,StringUtils.EMPTY, JacksonUtil.toJsonString(dataList));
			ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msg);
			/* 初始化指令队列 */
			this.instructionList = new LinkedList<>(insList);
			return;
		}
		log.error("{} 上注指令列表为空！暂停线程继续运行", getName());
		suspendThread();
		return ;
	}
	/**
	 * 开始初始化队列，让线程准备就绪
	 */
	public void start() {
		paramMap = ServiceUtil.util.redisService.hGetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
		/* 初始化指令队列 */
		this.initInstructionList();
		super.start();
	}

	/**
	 * 线程暂停
	 */
	public void suspendThread() {
		this.isSuspend = true;
		//推送信息，告诉前台，当前队列已经暂停
		notifyInstructionTopic(1);
	}
	
	/**
	 * 是否暂停
	 * @return
	 */
	public boolean isSuspend() {
		return isSuspend;
	}
	
	/**
	 * 是否停止
	 * @return
	 */
	public boolean isStop() {
		return isStop;
	}

	/**
	 * 线程继续
	 */
	public void resumeThread() {
		this.isSuspend = false;
		synchronized (this.lock) {
			this.lock.notify();
		}
		//推送信息，告诉前台，可以正常操作
		notifyInstructionTopic(2);
	}

	/**
	 * 线程中止
	 */
	public void stopThread() {
		this.isStop = true;
		//推送信息，告诉前台，当前队列已经中止
		notifyInstructionTopic(0);
	}
	
	/**
	 * 推送信息，告诉前台，当前队列的状态
	 * @param queueStatus 队列状态 {@link InstructionMessageVo.queueStatus}
	 */
	private void notifyInstructionTopic(Integer queueStatus) {
		//推送信息，告诉前台，当前队列的状态
		InstructionMessageVo vo  = new InstructionMessageVo();
		vo.setQueueStatus(queueStatus);
		WebSocketMessage msg = new WebSocketMessage(WebSocketPushEnum.INSTRUCTION,StringUtils.EMPTY, JacksonUtil.toJsonString(vo));
		ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msg);
	}

	/**
	 * 这个方法只能在run 方法中实现，不然会阻塞主线程，导致页面无响应
	 */
	private void onSuspend() {
		log.info("{}指令发送线程，已暂停！", getName());
		synchronized (this.lock) {
			try {
				this.lock.wait();
			} catch (InterruptedException e) {
				e.printStackTrace();
			}
		}
	}

	/**
	 * 线程工作时执行的内容
	 */
	private void onRunning() {
		/* 队列里还有指令未发送 */
		if(ObjectUtils.isNotEmpty(instructionList)) {
			/* 获取当前指令 */
			currInstruction = instructionList.element();
			this.instructionData.setTelemetryPlanInstructionId(currInstruction.getId());
			setInstructionStatus(InstructionStatusEnum.PREJUDGE_GOING, "前判中..");
			boolean isSuccess = validateRuleLink(false,InstructionStageTypeEnum.COMMON_BEFOR_JUDGE, InstructionStageTypeEnum.BEFOR_JUDGE,null,null);
			/*如果前判失败，入队列持续到判读成功为止*/
			if(!isSuccess) {
				setInstructionStatus(InstructionStatusEnum.HANDLE_SUCCESS, "前判进行中...");
				return;
			}
			log.info("{}指令前判，完成！执行结果为{}", getName(),isSuccess);
			//前判通过
			if(isSuccess) {
				//判断完成，没有异常，更改指令圈次状态，生成指令日志
				setInstructionStatus(InstructionStatusEnum.PREJUDGE_SUCCESS, "前判完成..");
				//通知 信息交互之前，需要再次判断是否可能 中止或者暂停
				if(isStop || isSuspend) return;
				//通知 信息交互微服务， 尝试发送指令到地面站,只要成功一次即可
				setInstructionStatus(InstructionStatusEnum.SEND_WAITING, "待发送至地面站");
				isSuccess = notifyInformationSendInstruction();
				//失败
				if(!isSuccess) {
					setInstructionStatus( InstructionStatusEnum.SEND_ERROR, "发送至地面站站失败");
					return;
				}
				//后判之前，需要再次判断是否可能 中止或者暂停
				if(isStop || isSuspend) return;
				setInstructionStatus(InstructionStatusEnum.AFTERJUDGE_GOING, "后判中");
				isSuccess = validateRuleLink(true,InstructionStageTypeEnum.COMMON_AFTER_JUDGE,InstructionStageTypeEnum.AFTER_JUDGE,"AfterJudgeErrorResendCount",500L);
				/* 后判校验成功，移除元素并更新状态 */
				if(isSuccess) {
					instructionList.poll();
					setInstructionStatus(InstructionStatusEnum.HANDLE_SUCCESS, "指令上注成功");
					return;
				}
				//通知信息交互，断线重连
				ServiceUtil.util.informationFeignService.reconnectServer(instructionData.getSatelliteId());
				ThreadUtil.safeSleep(errorSleepMillis);
				setInstructionStatus(InstructionStatusEnum.AFTERJUDGE_ERROR, "后判含有异常,待检查...");
				log.info("后判含有异常，已端口重连TCP，重新进行前判");
				return;
			}
			//判断完成，有异常，更改指令圈次状态，生成指令日志,并中断判断#####需要推送给前台
			setInstructionStatus(InstructionStatusEnum.PREJUDGE_WRONG, "前判含有异常,待检查...");
		}else {
			suspendThread();
			log.info("{}已完成当前圈次{}！", getName(),instructionData.getTelemetryPlanId());
		}
	}
	
	/**
	 * 通知信息交互微服务，发送指令
	 * @param currInstruction 指令对象
	 * @return
	 */
	private boolean notifyInformationSendInstruction() {
		InstructionDataMessage sendData = new InstructionDataMessage();
		//深copy 避免影响当前实体
		BeanUtils.copyProperties(currInstruction,sendData);
		sendData.setRawContent(currInstruction.getContent());
		sendData.setDescription(currInstruction.getDescription());
		sendData.setSendType(currInstruction.getSendType());
		sendData.setSatelliteId(instructionData.getSatelliteId());
		//获取对地面站发送信息失败的重发次数
		String resendCount = ServiceUtil.util.enumerateService.getEntityByCache("SendDataErrorResendCount").getValue();
		for (int index = 0; index < Integer.valueOf(resendCount); index++) {
			CommonResponse<Object> ret = ServiceUtil.util.informationFeignService.sendInstruction(sendData);
			log.info("informationFeign return ::: {}"+JacksonUtil.toJsonString(ret));
			/*成功，更改指令圈次状态，生成指令日志*/
			if(ret.isStatus()) {
				setInstructionStatus(InstructionStatusEnum.SEND_SUCCESS, "发送至地面站成功");
				pushInstructionData("instructionSend",currInstruction.getUpdateTime(), InstructionStatusEnum.SEND_SUCCESS.getStatus(), "指令发往地面站",null);
				return true;
			}
			//失败等待在发送
			ThreadUtil.safeSleep(errorSleepMillis);
		}
		return false;
	}
	
	/**
	 * 
	 * @param isAfterJudge  是否为后判
	 * @param common  公共判断类型【公共前判，公共后判】
	 * @param other   其他判断类型【私有前判，私有后判】
	 * @param resendCountKey 重试判断次数的缓存KEY
	 * @param sleepMillis 每次重试的时间间隔
	 * @return 校验当前指令是否符合规则
	 */
	private boolean validateRuleLink(boolean isAfterJudge,InstructionStageTypeEnum common,InstructionStageTypeEnum other,String resendCountKey,Long sleepMillis) {
		String msgType = isAfterJudge?"afterJudge":"preJudge";
		log.info("{}=>>{}指令{}....", currInstruction.getDescription(),msgType, currInstruction.getId());
		/* 指令规则获取 */
        LinkedList<BInstructionRule> rules = new LinkedList<BInstructionRule>();
        rules.addAll(getInstructionRule(common,other));
		//如果有判端次数限制，则获取
         int resendCount = 999999;
        if(StringUtils.isNotBlank(resendCountKey)) {
           //获取判断失败 重试次数
        	resendCount = Integer.valueOf(ServiceUtil.util.enumerateService.getEntityByCache(resendCountKey).getValue());
		}
        //尝试次数
        int tryResendCount = 0;
        //缓存data
        BParamData beforParamData = null;
        /* 开始遍历队列*/
        while (!rules.isEmpty()) {
			BInstructionRule rule = rules.element();
			BParamData paramData = null;
			/* 没有缓存data就去数据库取最新的 */
			if(null == beforParamData) {
				paramData = ServiceUtil.util.paramDataService.lambdaQuery()
						.eq(BParamData::getSatelliteId, rule.getSatelliteId())
						.eq(BParamData::getParamId, rule.getParamId())
						.eq(BParamData::getDelayFlag,false)
						.orderByDesc(BParamData::getInsertTime).last("limit 1 offset 0").one();
			}else {
				paramData = beforParamData;
			}
			/* 校验数据 */
			boolean isSuccess = validateInstructionRule(paramData,rule, msgType);
			/* 如果校验成功，移除缓存data */
			if(isSuccess) {
				beforParamData = null;
				rules.pop();
			}else {
				/*
				 * 4判断随时间无变化
				   5判断随时间递减
				   6判断随时间递增
				   8模加  以上判读类型，如果判断失败，保留上一帧的数据
				 */
				tryResendCount++;
				if(isAfterJudge && (rule.getRuleType().equals(RuleTypeConstant.NO_CHANGE_OVER_TIME)
						|| rule.getRuleType().equals(RuleTypeConstant.DECREASE_WITH_TIME)
						|| rule.getRuleType().equals(RuleTypeConstant.INCREASE_WITH_TIME)
						|| rule.getRuleType().equals(RuleTypeConstant.MODULE_STACK))) {
					beforParamData = paramData;
					log.info("判断失败，保留上一帧的数据");
				}
				if(tryResendCount > resendCount) {
					return false;
				}
				log.info("尝试再次{}，当前尝试次数{}",msgType,tryResendCount);
				ThreadUtil.safeSleep(sleepMillis);
			}
		}
		return rules.isEmpty();
	}
	
	private  boolean validateInstructionRule(BParamData paramData,BInstructionRule rule,String msgType) {
		//如果没有获取到BParamData，直接跳出循环
		if(ObjectUtils.isEmpty(paramData)) {
			log.error("{} ## paramData 获取错误 ，ParamId {} ",msgType,rule.getParamId());
			ThreadUtil.safeSleep(100);
			return false;
		}
		Object paramObj = paramMap.get(rule.getParamId().toString());
		if(ObjectUtils.isEmpty(paramObj)) {
			log.error("{} ## 查找param失败，id为{}",msgType,rule.getParamId());
			return false;
		}
		/* 校验并获取规则描述 */
		String ruleDesc = null;
		try {
			ruleDesc =ServiceUtil.util.instructionValidateService.validateParamInfo(paramData, rule);
		}catch (Exception e) {
			log.error(e.getMessage(),e);
		}
		boolean isSuccess = StringUtil.isNotEmpty(ruleDesc);
		//查询出Param用来做推送展示处理
		BParam bParam = JacksonUtil.parseObject(paramObj.toString(), BParam.class);
		log.info("{}## ParamId【{}】 校验{}【{}】结果{}",msgType,rule.getParamId(),bParam.getParaCode(),bParam.getParaName(),isSuccess);
		//如果失败直接跳出循环
		if(!isSuccess) {
			return false;
		}
		//描述解析处理
		String parseDesc= StringUtil.parseProcDesc(bParam.getParaName(), bParam.getProcDesc(), ruleDesc);
		//实时遥测速览实体生成
		InstructionParamVo  paramVo = new InstructionParamVo(bParam.getParaCode(),bParam.getParaName(), bParam.getId());
		BeanUtils.copyProperties(paramData, paramVo);
		Integer sendStatus = isSuccess?currInstruction.getSendStatus()+1:currInstruction.getSendStatus()+2;
		pushInstructionData(msgType,LocalDateTime.now(),sendStatus, bParam.getParaCode().concat(StringUtils.SPACE).concat(parseDesc),paramVo);
		return isSuccess;
	}
	
	/**
	 * 把推送instructionData 至 websocket Mq，并记录
	 * @param msgType  消息类型
	 * @param updateTime  更新时间
	 * @param sendStatus 发送状态
	 * @param parseDesc 源码值描述
	 * @param paramVo 当前的paramData信息展示
	 */
	
	private void pushInstructionData(String msgType,LocalDateTime updateTime,Integer sendStatus, String parseDesc,InstructionParamVo  paramVo) {
		//跟新对象
		instructionData.setSendStatus(sendStatus);
		instructionData.setDescription(parseDesc);
		
		InstructionMessageVo dataMsg = new InstructionMessageVo();
		BeanUtils.copyProperties(instructionData, dataMsg);
		dataMsg.setId(instructionData.getTelemetryPlanInstructionId());
		dataMsg.setUpdateTime(updateTime);
		
		//这里需要把推送的消息记录到redis,用户有可能会刷新页面
		String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_TELEMETRY_PLAN_INSTRUCTION_ID, instructionData.getTelemetryPlanInstructionId());
		List<InstructionMessageVo> instructionLogList = new ArrayList<>();
		
		if(!ObjectUtils.isEmpty(paramVo)) {
			String paramKey = String.format(RedisGlobalConstant.HASH_SMC_INSTRUCTION_TELEMETRY_PLAN_INSTRUCTION_ID_PARAM,instructionData.getTelemetryPlanInstructionId());
 			ServiceUtil.util.redisService.lPushLeft(paramKey, JacksonUtil.toJsonString(paramVo),60*60);
 			List<InstructionMessageVo> paramDataList = new ArrayList<>();
 			ServiceUtil.util.redisService.lRange(paramKey, 0,-1).forEach(item->{
 				paramDataList.add(JacksonUtil.parseObject(item.toString(), InstructionMessageVo.class));
 			});
 			dataMsg.setParamData(paramDataList);
		}
		
		//推送至 websocket 队列MQ
		WebSocketMessage msg = new WebSocketMessage(WebSocketPushEnum.INSTRUCTION,StringUtils.EMPTY, JacksonUtil.toJsonString(dataMsg));
		ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, msg);
		
		Object redisObj = ServiceUtil.util.redisService.hGet(redisKey, msgType);
		if(ObjectUtils.isNotEmpty(redisObj)) {
			instructionLogList = JacksonUtil.parseObject(redisObj.toString(), new TypeReference<List<InstructionMessageVo>>() {
			});
		}
		instructionLogList.add(dataMsg);
		ServiceUtil.util.redisService.hSet(redisKey, msgType, JacksonUtil.toJsonString(instructionLogList),60*60);
	}
	
	/**
	 * 
	 * @param instructionType	指令类型
	 * @param common  公共判断类型【公共前判，公共后判】
	 * @param other   其他判断类型【私有前判，私有后判】
	 * @return 指令校验规则列表
	 */
	private List<BInstructionRule> getInstructionRule(InstructionStageTypeEnum common,InstructionStageTypeEnum other) {
		 /* 指令规则 */
        List<BInstructionRule> rules = new ArrayList<>();
		/* 公共前后判规则获取 */
        List<BInstructionRule> commonAfterRules = ServiceUtil.util.instructionRuleService.getEntityByCache(common,instructionData.getSatelliteId(), null);
		if(ObjectUtils.isNotEmpty(commonAfterRules)) {
			rules.addAll(commonAfterRules);
		}
		/* 若为直接/间接指令，需要去找指令对应的指令判断规则 */
		if(InstructionTypeEnum.DIRECT_INSTRUCTION.getType().equals(currInstruction.getInstructionType())
				|| InstructionTypeEnum.INDIRECT_INSTRUCTION.getType().equals(currInstruction.getInstructionType())) {
			 List<BInstructionRule> beforRules = ServiceUtil.util.instructionRuleService.getEntityByCache(other,instructionData.getSatelliteId(), currInstruction.getInstructionId());
			 if(ObjectUtils.isNotEmpty(beforRules)) {
					rules.addAll(beforRules);
			 }
		}
		return rules;
	}
	/**
	 * 更新圈次状态，插入指令变更日志
	 * 
	 * @param instruction 圈次指令
	 * @param statusEnum 状态枚举
	 * @param desc	描述
	 */
	 private void setInstructionStatus(InstructionStatusEnum statusEnum, String desc) {
		    currInstruction.setSendStatus(statusEnum.getStatus());
	        Integer newStatus = statusEnum.getStatus();
	        Long instructionId = currInstruction.getId();
	        Object currentSatelliteTime = ServiceUtil.util.redisService.hGet(
					String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, instructionData.getSatelliteId()),
					"satelliteTime");
	        if (null != currentSatelliteTime) {
	            /* 获取指令原始状态 */
	            RTelemetryPlanInstruction oldInstruction = ServiceUtil.util.telemetryPlanInstructionService.getById(instructionId);
	            Integer oldStatus = ObjectUtils.isEmpty(oldInstruction.getSendStatus()) ? 0 : oldInstruction.getSendStatus();
	            String oldStatusDesc = ObjectUtils.isEmpty(oldInstruction.getSendDesc()) ? StringUtil.EMPTY : oldInstruction.getSendDesc();
	            if (!newStatus.equals(oldStatus)) {
	                /* 插入指令变更日志 */
	                STelemetryPlanInstructionLog instructionLog = new STelemetryPlanInstructionLog();
	                instructionLog.setOldValue(oldStatus);
	                instructionLog.setOldDesc(oldStatusDesc);
	                instructionLog.setNewValue(newStatus);
	                instructionLog.setNewDesc(desc);
	                instructionLog.setSatelliteTime(
							DateUtil.toLocalDateTime(currentSatelliteTime.toString(), "yyyy-MM-dd HH:mm:ss"));
	                instructionLog.setInsertTime(LocalDateTime.now());
	                instructionLog.setInstructionId(instructionId);
	                instructionLog.setSatelliteId(instructionData.getSatelliteId());
	                ServiceUtil.util.instructionLogService.saveIntoPartition(instructionLog);
	            }
	        }
	        currInstruction.setUpdateTime(LocalDateTime.now());
	        /* 变更指令表中当前指令状态 */
	        ServiceUtil.util.telemetryPlanInstructionService.lambdaUpdate()
	                .eq(RTelemetryPlanInstruction::getId, instructionId)
	                .set(RTelemetryPlanInstruction::getSendStatus, newStatus)
	                .set(RTelemetryPlanInstruction::getUpdateTime, currInstruction.getUpdateTime())
	                .set(RTelemetryPlanInstruction::getSendDesc, desc).update();
	    }

	 /**
	  * 移除队列中的指令
	  * @param instruction 指令
	  * @return
	  */
	public void removeInstruction(RTelemetryPlanInstruction instruction) {
		 instructionList.remove(instruction);
	}
	
	/**
	 * 
	 * @param insertType
	 * 1插入队列当前位置
     * 2追加至当前队列尾部
	 * @return
	 */
	public RTelemetryPlanInstruction getNodeInstruction(InsInsertTypeEnum insertType) {
		switch (insertType) {
			case FIRST_NODE:
				return instructionList.peekFirst();
			case LAST_NODE:
				return instructionList.peekLast();
			default:
				return null;
		}
	}
	
    /**
     * 在待发送指令队列末尾添加新指令
     */
    public void addInstructionToLast(List<RTelemetryPlanInstruction> data) {
        this.instructionList.addAll(data);
    }
    /**
     * 在待发送指令队列最前端添加新指令
     */
    public void addInstructionToFirst(List<RTelemetryPlanInstruction> data) {
        this.instructionList.addAll(0, data);
    }

}
