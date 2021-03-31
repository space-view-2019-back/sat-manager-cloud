package com.ht.info.netty.client.instruction;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import com.ht.cloud.entity.BInstructionFormat;
import com.ht.cloud.entity.BInstructionRule;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.entity.RSatelliteInstruction;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.utils.thread.ThreadUtil;
import com.ht.info.constant.SatInfoGlobalConstant;
import com.ht.info.enums.InstructionStatusEnum;
import com.ht.info.netty.client.BaseClient;
import com.ht.info.netty.client.BaseClientInitialize;
import com.ht.info.utils.ClassUtils;
import com.ht.info.utils.ServiceUtil;
import com.ht.info.vo.instruction.station.CRTInstructionData;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-14
 **/

@Slf4j
public class BaseInstructionClient extends BaseClient {
    
	public BaseInstructionClient(String host, int port, BSatellite satellite, String clientDesc) {
		super(host, port, satellite, clientDesc);
	}

	protected Thread instructionSendThead;
	protected boolean stopSendThread = false;
	protected LinkedList<RTelemetryPlanInstruction> instructionList;
	protected final int pollingTime = 500;
	protected int resendCount = 0; // 错误重发次数
	protected LocalDateTime afterJudgeBeginTime; // 后判开始时间
	
	public void connect() {
		setHandler(new BaseClientInitialize(this,null));
		super.connect();
	}
	
	public void sendInstructions() {
    	
    	/* 检查是否已有相同线程 若有则先停止之前线程 */
        if (this.instructionSendThead != null) {
            this.interruptSendError(getClientDesc()+ "过境，指令上注进程开启,待发指令条数:" + (this.instructionList.size() + 1));
            while (this.instructionSendThead != null) {
                ThreadUtil.sleep(this.pollingTime);
            }
        }
        
        instructionSendThead = new Thread(() -> {
            outer:
            for (; ; ) {
                /* 判断当前线程是否已被中断 */
                if (this.stopSendThread) {
                    this.instructionSendThead = null;
                    this.stopSendThread = false;
                    break;
                }
                
                /* 获取指令 */
                RTelemetryPlanInstruction temp = instructionList.get(0);

                /* 指令前判 */
                String msg = "数据块上注::指令前判\r\n";
                
                RSatelliteInstruction beforInstruction = ServiceUtil.util.satelliteInstructionService.getEntityByCache(getSatellite().getId(), 1);
                for (String ruleId : beforInstruction.getInstructionRuleId().split(",")) {
                	BInstructionRule bInstructionRule = ServiceUtil.util.instructionRuleService.getEntityByCache(Long.valueOf(ruleId));
                    BParam param = ServiceUtil.util.paramService.getEntityByCache(getSatellite().getId(),bInstructionRule.getParaCode());
                    if (param == null) {
                        String desc = "前判进行中...";
                        log.info(msg + desc);
                        this.setInstructionStatus(temp, InstructionStatusEnum.PREJUDGE_GOING, desc);
                        ThreadUtil.sleep(this.pollingTime);
                        continue outer;
                    }
                    BParamData dataParam = ServiceUtil.util.paramDataService.lambdaQuery().eq(BParamData::getParamId, param.getId()).orderByDesc(BParamData::getId).last(SatInfoGlobalConstant.FIRST_SQL).one();
            		if (null == dataParam
            				|| !bInstructionRule.getRuleValue().equals(dataParam.getParamValue().toString())) {
                        String desc = "前判进行中...";
                        log.info(msg + desc);
                        this.setInstructionStatus(temp, InstructionStatusEnum.PREJUDGE_GOING, desc);
                        ThreadUtil.sleep(this.pollingTime);
                        continue outer;
                    }
                }
                
                
                String desc = "前判通过";
                log.info(msg + desc);
                this.setInstructionStatus(temp, InstructionStatusEnum.PREJUDGE_SUCCESS, desc);
                ThreadUtil.sleep(this.pollingTime);

                /* 指令发送 */
                msg = "数据块上注::指令发送\r\n";
                desc = "指令等待发送中...";
                log.info(msg + desc);
                this.setInstructionStatus(temp, InstructionStatusEnum.SEND_WAITING, desc);

                RTelemetryPlanInstruction pop = instructionList.pop();
                Integer sort = pop.getSort();
                String description = pop.getDescription();
                String rawContent = pop.getRawContent();
                
                // 从 redis 获取指令模板
                BInstructionFormat format = ServiceUtil.util.instructionFormatService.getEntityByCache(getSatellite().getId());
                try {
                	 CRTInstructionData crt = new CRTInstructionData();
                     Object obj = ClassUtils.newInstructionInstance(format.getFrameType(), format.getFrameConfig(), rawContent);
                     ClassUtils.invoke(crt, "instructionData", obj);
                     this.sendData(crt.toString());
                }catch (Exception e) {
					e.printStackTrace();
					break;
				}

                desc = "指令发送成功！";
                log.info(msg + desc);
                this.setInstructionStatus(temp, InstructionStatusEnum.SEND_SUCCESS, desc);

                /* 指令后判 */
                afterJudgeBeginTime = LocalDateTime.now();
                
                
                RSatelliteInstruction afterInstruction = ServiceUtil.util.satelliteInstructionService.getEntityByCache(getSatellite().getId(), 2);
                for (; ; ) {
                    /* 判断当前线程是否已被中断 */
                    if (this.stopSendThread) {
                        continue outer;
                    }
                    /* 限定后判时间在5s内，超时则重发 */
                    if (Duration.between(this.afterJudgeBeginTime, LocalDateTime.now()).toMillis() >= 5000) {
                        //不超过3次
                        if (this.resendCount < 3) {
                            ++this.resendCount;
                            /* 断线重连 */
                            super.reconnect();
                            /* 重新将指令加入发送队列中等待重发 */
                            this.instructionList.push(pop);
                            desc = "上注指令结果异常，指令重发！";
                            log.info(msg + desc);
                            this.setInstructionStatus(temp, InstructionStatusEnum.AFTERJUDGE_ERROR, desc);
                        } else { /* 连发3次指令上注结果都是异常 */
                            this.resendCount = 0;
                            /* 停止指令发送 */
                            desc = "上注指令结果异常，且重发超过3次,后续指令停止发送！";
                            log.info(msg + desc);
                            this.setInstructionStatus(temp, InstructionStatusEnum.AFTERJUDGE_ERROR, desc);
                            continue outer;
                        }
                    }
                    msg = "数据块上注::指令后判\r\n" + "指令序号为:" + sort + "\r\n指令描述为:" + description + "\r\n";
                    
                    for (String ruleId : afterInstruction.getInstructionRuleId().split(",")) {
                    	BInstructionRule bInstructionRule = ServiceUtil.util.instructionRuleService.getEntityByCache(Long.valueOf(ruleId));
    					//1。固定值判断不符合预期值
                    	//2。随时间变化类型值 不符合预期值 ，都休眠再次判断 check
                    	String ruleVal = bInstructionRule.getRuleValue();
                    	BParam param = ServiceUtil.util.paramService.getEntityByCache(getSatellite().getId(),bInstructionRule.getParaCode());
                    	BParamData dataParam = ServiceUtil.util.paramDataService.lambdaQuery().eq(BParamData::getParamId, param.getId()).orderByDesc(BParamData::getId).last(SatInfoGlobalConstant.FIRST_SQL).one();
                    	if(null == dataParam 
                    			||(bInstructionRule.getRuleType().equals(1) 
                    			&& !ruleVal.equals(dataParam.getParamValue().toString()))
                    			||(bInstructionRule.getRuleType().equals(2) && ruleVal.equals(dataParam.getParamValue().toString()))) {
                    		desc = String.format("上注数据块[%s]不符合插入规则", bInstructionRule.getParaCode());
                            log.info(msg + desc);
                            this.setInstructionStatus(temp, InstructionStatusEnum.AFTERJUDGE_GOING, desc);
                            ThreadUtil.sleep(this.pollingTime);
                            continue;
    					}
                    }
                    desc = "指令上注成功";
                    log.info(msg + desc);
                    this.setInstructionStatus(temp, InstructionStatusEnum.HANDLE_SUCCESS, desc);
                    break;
                }
                /* 判断是否还有指令，若没有则退出 */
                if (instructionList.size() == 0) {
                    this.interruptSendSuccess("所有指令上注完毕!");
                    this.instructionSendThead = null;
                    this.stopSendThread = false;
                    break;
                }

                /* 休眠 */
                ThreadUtil.sleep(this.pollingTime);
            }
        });
        instructionSendThead.start();
        
    	
    }
  
    /**
     * 获取本圈次指令
     */
    public void getInstructions() {
    	log.info("getInstructions>>>>>>>>>>>>>>");
        /* 查看本次参数接收有无对应圈次 */
        LocalDateTime now = LocalDateTime.now();
        List<BTelemetryPlan> planList = ServiceUtil.util.telemetryPlanService.lambdaQuery()
                .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
                .eq(BTelemetryPlan::getSatelliteId, getSatellite().getId())
                .orderByAsc(BTelemetryPlan::getScheduledStartTime)
                .list();
        if (!planList.isEmpty()) {
            BTelemetryPlan currentPlan = planList.get(0);// 获取当前圈次
            /* 获取当前圈次指令 */
            List<RTelemetryPlanInstruction> instructionList = ServiceUtil.util.planInstructionService.lambdaQuery()
                    .eq(RTelemetryPlanInstruction::getTelemetryPlanId, currentPlan.getId())
                    .ne(RTelemetryPlanInstruction::getStatus, InstructionStatusEnum.HANDLE_SUCCESS.getStatus())
                    .orderByAsc(RTelemetryPlanInstruction::getSort).list();
            if (!instructionList.isEmpty()) {
                /* 发送指令 */
                this.instructionList = new LinkedList<>(instructionList);
                this.sendInstructions();
            }
        }
    }


    public void interruptSendSuccess(String msg) {
        if (this.instructionSendThead == null) {
            return;
        }
        this.stopSendThread = true;
        log.info(msg);
    }

    public void interruptSendError(String msg) {
        if (this.instructionSendThead == null) {
            return;
        }
        this.stopSendThread = true;
        log.error(msg);
    }

    /**
     * 设置指令新状态
     */
    public void setInstructionStatus(RTelemetryPlanInstruction instruction, InstructionStatusEnum statusEnum, String desc) {
        Integer newStatus = statusEnum.getStatus();
        Long instructionId = instruction.getId();
        
        /* 实时固定遥测包星时  key-satelliteId,value-实遥星时*/
        //#### 需从redis获取
        Map<Long, LocalDateTime> currentSatelliteTime = new HashMap<>();
        if (currentSatelliteTime.get(getSatellite().getId()) != null) {
            /* 获取指令原始状态 */
            RTelemetryPlanInstruction oldInstruction = ServiceUtil.util.planInstructionService.getById(instructionId);
            Integer oldStatus = oldInstruction.getStatus() == null ? 0 : oldInstruction.getStatus();
            String oldStatusDesc = oldInstruction.getStatusDesc() == null ? "" : oldInstruction.getStatusDesc();
            if (!newStatus.equals(oldStatus)) {
                /* 插入指令变更日志 */
                STelemetryPlanInstructionLog instructionLog = new STelemetryPlanInstructionLog();
                instructionLog.setOldValue(oldStatus);
                instructionLog.setOldDesc(oldStatusDesc);
                instructionLog.setNewValue(newStatus);
                instructionLog.setNewDesc(desc);
                instructionLog.setSatelliteTime(currentSatelliteTime.get(getSatellite().getId()));
                instructionLog.setInsertTime(LocalDateTime.now());
                instructionLog.setInstructionId(instructionId);
                instructionLog.setSatelliteId(getSatellite().getId());
                ServiceUtil.util.instructionLogService.saveIntoPartition(instructionLog);
            }
        }
        /* 变更指令表中当前指令状态 */
        ServiceUtil.util.planInstructionService.lambdaUpdate()
                .eq(RTelemetryPlanInstruction::getId, instructionId)
                .set(RTelemetryPlanInstruction::getStatus, newStatus)
                .set(RTelemetryPlanInstruction::getUpdateTime, LocalDateTime.now())
                .set(RTelemetryPlanInstruction::getStatusDesc, desc).update();
    }
    public static void main(String[] args) {
        BInstructionFormat format = new BInstructionFormat();
        format.setFrameConfig("{\"addressCode\":\"8775\",\"xorKey\":\"146F\",\"repeatCount\":\"64\"}");
        format.setFrameType("SuSat");
        String rawContent = "037540FF0080D2001A0E1FE29F3318AAAA0E1FE2A03405AAAA0E1FE2A13313AAAA0E1FE3750A16AAAA0E1FE3760A40AAAA0E1FE389460166AA0E1FE38A4F0066AA0E1FE38B0F03AAAA0E1FE3914F0166AA0E1FE3920F0DAAAA0E1FE3930F10AAAA0E1FE3940E02AAAA0E1FE3970F00AAAA0E1FE39A0E0CAAAA0E1FE3A80E10AAAA0E1FE5EC0E0DAAAA0E1FE5ED3316AAAA0E1FE5EE0F01AAAA0E1FE5EF4F01AA990E1FE5F03314AAAA0E1FE5F13404AAAA0E1FE5F24F00AA990E1FE5F30A41AAAA0E1FE6E30E11AAAA0E1FE6E54601AA990E1FE6E70A17AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAF869";
        try {
        	 CRTInstructionData crt = new CRTInstructionData();
//           ClassUtil.invoke(crt.getClass(), callMethod,)
             Object obj = ClassUtils.newInstructionInstance(format.getFrameType(), format.getFrameConfig(), rawContent);
             System.out.println(obj.toString());
             ClassUtils.invoke(crt, "instructionData", obj);
             System.out.println(crt.toString());
//             this.sendData(crt.toString());
        }catch (Exception e) {
			e.printStackTrace();
		}
	}
}
