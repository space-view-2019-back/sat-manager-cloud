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
import com.ht.cloud.dao.mapper.BCaretakerPlanManaageMapper;
import com.ht.cloud.dao.mapper.SUserMapper;
import com.ht.cloud.entity.BCaretakerPlanManaage;
import com.ht.cloud.entity.SCaretakerLog;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.TaskTypeEnum;
import com.ht.cloud.service.IBCaretakerLogApprovalService;
import com.ht.cloud.service.IBCaretakerPlanManaageService;
import com.ht.cloud.service.ISCaretakerLogService;
import com.ht.cloud.service.ISRoleService;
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
public class BCaretakerPlanManaageServiceImpl extends ServiceImpl<BCaretakerPlanManaageMapper, BCaretakerPlanManaage> implements IBCaretakerPlanManaageService {

	@Autowired
	SUserMapper userMapper;
	
	@Autowired
	BCaretakerPlanManaageMapper caretakerPlanManaageMapper;
	
	@Autowired
	IBCaretakerLogApprovalService caretakerLogApprovalService;
	
	@Autowired
	ISCaretakerLogService caretakerLogService;
	
	@Autowired
	RocketMQTemplate rocketMQTemplate;
	
    @Autowired
    private ISRoleService roleService;
	
	private static final String  APPROVAL_TITLE_INFO="%s_%s_待审批";
	
	@Override
	public void autoAssignToCaretakerUser(BCaretakerPlanManaage data) {
        //计算出最近三天运管人员当前任务的分配最少的ID
		LocalDateTime end = LocalDateTime.now();
		LocalDateTime start  = end.minusDays(3);
		Long roleId = roleService.getRoleIdByName(GlobalConstant.MAINTAIN_ROLE_NAME);
		Long userId = caretakerPlanManaageMapper.queryMinPlanCountUserId(data.getPlanType(),roleId, start, end);
		//分配值班任务
		BCaretakerPlanManaage addEty = new BCaretakerPlanManaage();
		addEty.setCaretakerUserId(userId);
		addEty.setPlanId(data.getPlanId());
		addEty.setPlanType(data.getPlanType());
		addEty.setInsertTime(LocalDateTime.now());
		addEty.setSatelliteId(data.getSatelliteId());
		caretakerPlanManaageMapper.insert(addEty);
	}

	
	@Override
	public boolean manuallyAssignToCaretakerUser(BCaretakerPlanManaage data) {
		lambdaUpdate().eq(BCaretakerPlanManaage::getPlanId, data.getPlanId())
		  .eq(BCaretakerPlanManaage::getPlanType, data.getPlanType()).remove();
		data.setInsertTime(LocalDateTime.now());
		caretakerPlanManaageMapper.insert(data);
		return true;
	}
	
	@Override
	public boolean  startPlan(BCaretakerPlanManaage data) {
		return lambdaUpdate().set(BCaretakerPlanManaage::getStartTime, LocalDateTime.now())
					  .eq(BCaretakerPlanManaage::getPlanId, data.getPlanId())
					  .eq(BCaretakerPlanManaage::getPlanType, data.getPlanType())
					  .isNull(BCaretakerPlanManaage::getStartTime).update();
	}

	@Override
	public boolean endPlan(BCaretakerPlanManaage data,String message) {
		BCaretakerPlanManaage dbInfo = lambdaQuery().eq(BCaretakerPlanManaage::getPlanId, data.getPlanId())
					  .eq(BCaretakerPlanManaage::getPlanType, data.getPlanType())
		  			  .isNull(BCaretakerPlanManaage::getEndTime).one();
		//完成值班计划，发送审批计划
		if(dbInfo != null) {
			//可能是方案不可行，直接拒绝任务需求
			if(ObjectUtils.isEmpty(dbInfo.getStartTime())) {
				dbInfo.setStartTime(LocalDateTime.now());
			}
			dbInfo.setEndTime(LocalDateTime.now());
			saveOrUpdate(dbInfo);
			//查找出领导角色下的ID
			Long roleId = roleService.getRoleIdByName(GlobalConstant.LEADER_ROLE_NAME);
			List<SUser> userList = userMapper.getUserByRoleId(roleId);
			caretakerLogApprovalService.generateApprovalInfo(dbInfo.getId());
			
			List<String> mobileList  = new ArrayList<String>();
			//这里后续需要发送内部消息和推送钉钉消息
			for (SUser user : userList) {
				mobileList.add(user.getMobile());
			}
			DingTalkMessage msg = new DingTalkMessage();
			msg.setType(DingTalkLogEnum.APPROVAL_LOG.getValue());
			msg.setSatelliteId(data.getSatelliteId());
			String taskDesc = TaskTypeEnum.getEnumByType(data.getPlanType()).getDesc().concat("任务");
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
			rocketMQTemplate.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(msg.getSatelliteId())),JacksonUtil.toJsonString(msg) ,new SendCallback() {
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
