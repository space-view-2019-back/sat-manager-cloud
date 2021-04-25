package com.ht.cloud.service.impl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.apache.commons.lang3.ObjectUtils;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.constant.GlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.SCaretakerPlanManaageMapper;
import com.ht.cloud.dao.mapper.SUserMapper;
import com.ht.cloud.entity.SCaretakerLog;
import com.ht.cloud.entity.SCaretakerPlanManaage;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.PlanTypeEnum;
import com.ht.cloud.service.ISCaretakerLogApprovalService;
import com.ht.cloud.service.ISCaretakerLogService;
import com.ht.cloud.service.ISCaretakerPlanManaageService;
import com.ht.cloud.utils.JacksonUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
@Service
@Slf4j
public class SCaretakerPlanManaageServiceImpl extends ServiceImpl<SCaretakerPlanManaageMapper, SCaretakerPlanManaage> implements ISCaretakerPlanManaageService {

	@Autowired
	SUserMapper userMapper;
	
	@Autowired
	SCaretakerPlanManaageMapper caretakerPlanManaageMapper;
	
	@Autowired
	ISCaretakerLogApprovalService caretakerLogApprovalService;
	
	@Autowired
	ISCaretakerLogService caretakerLogService;
	
	@Autowired
	RocketMQTemplate rocketMQTemplate;
	
	private static final String  APPROVAL_TITLE_INFO="%s_%s_待审批";
	
	@Override
	public void autoAssignToCaretakerUser(SCaretakerPlanManaage data) {
        //计算出最近三天运管人员当前任务的分配最少的ID
		LocalDateTime end = LocalDateTime.now();
		LocalDateTime start  = end.minusDays(3);
		Long userId = caretakerPlanManaageMapper.queryMinPlanCountUserId(data.getPlanType(),GlobalConstant.MAINTAIN_ROLE_ID, start, end);
		//分配值班任务
		SCaretakerPlanManaage addEty = new SCaretakerPlanManaage();
		addEty.setCaretakerUserId(userId);
		addEty.setPlanId(data.getPlanId());
		addEty.setPlanType(data.getPlanType());
		addEty.setInsertTime(LocalDateTime.now());
		addEty.setSatelliteId(data.getSatelliteId());
		caretakerPlanManaageMapper.insert(addEty);
	}

	
	@Override
	public boolean manuallyAssignToCaretakerUser(SCaretakerPlanManaage data) {
		lambdaUpdate().eq(SCaretakerPlanManaage::getPlanId, data.getPlanId())
		  .eq(SCaretakerPlanManaage::getPlanType, data.getPlanType()).remove();
		data.setInsertTime(LocalDateTime.now());
		caretakerPlanManaageMapper.insert(data);
		return true;
	}
	
	@Override
	public boolean  startPlan(SCaretakerPlanManaage data) {
		return lambdaUpdate().set(SCaretakerPlanManaage::getStartTime, LocalDateTime.now())
					  .eq(SCaretakerPlanManaage::getPlanId, data.getPlanId())
					  .eq(SCaretakerPlanManaage::getPlanType, data.getPlanType())
					  .isNull(SCaretakerPlanManaage::getStartTime).update();
	}

	@Override
	public boolean endPlan(SCaretakerPlanManaage data,String message) {
		SCaretakerPlanManaage dbInfo = lambdaQuery().eq(SCaretakerPlanManaage::getPlanId, data.getPlanId())
					  .eq(SCaretakerPlanManaage::getPlanType, data.getPlanType())
		  			  .isNull(SCaretakerPlanManaage::getEndTime).one();
		//完成值班计划，发送审批计划
		if(dbInfo != null) {
			//可能是方案不可行，直接拒绝任务需求
			if(ObjectUtils.isEmpty(dbInfo.getStartTime())) {
				dbInfo.setStartTime(LocalDateTime.now());
			}
			dbInfo.setEndTime(LocalDateTime.now());
			saveOrUpdate(dbInfo);
			//查找出领导角色下的ID
			List<SUser> userList = userMapper.getUserByRoleId(GlobalConstant.LEADER_ROLE_ID);
			caretakerLogApprovalService.generateApprovalInfo(dbInfo.getId());
			
			List<String> mobileList  = new ArrayList<String>();
			//这里后续需要发送内部消息和推送钉钉消息
			for (SUser user : userList) {
				mobileList.add(user.getMobile());
			}
			DingTalkMessage msg = new DingTalkMessage();
			msg.setType(DingTalkLogEnum.APPROVAL_LOG.getValue());
			msg.setSatelliteId(data.getSatelliteId());
			String taskDesc = PlanTypeEnum.getEnumByType(data.getPlanType()).getDescription();
			msg.setTitle(String.format(APPROVAL_TITLE_INFO, taskDesc,dbInfo.getPlanId()));
			msg.setMobileList(mobileList);
			msg.setIsAddTitleAndTime(true);
			StringBuffer sb = new StringBuffer();
			
			//查找出计划日志,拼接内容
			List<SCaretakerLog> logs = caretakerLogService.lambdaQuery().eq(SCaretakerLog::getCaretakerPlanId, dbInfo.getId()).list();
			for (SCaretakerLog log : logs) {
				sb.append(log.getLogType()).append(" : ").append(log.getContent()).append("\n");
			}
			sb.append(message);
			msg.setContent(sb.toString());
			msg.setSatelliteId(dbInfo.getSatelliteId());
			rocketMQTemplate.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG,JacksonUtil.toJsonString(msg) ,new SendCallback() {
				@Override
				public void onSuccess(SendResult sendResult) {
					//发送失败
					if(!SendStatus.SEND_OK.equals(sendResult.getSendStatus())) {
						log.error(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG+"发送失败..."+sendResult.getMsgId());
					}
				}
				@Override
				public void onException(Throwable e) {
					log.error(e.getMessage(),e);
				}
			});
			return true;
		}
		return false;
	}


}
