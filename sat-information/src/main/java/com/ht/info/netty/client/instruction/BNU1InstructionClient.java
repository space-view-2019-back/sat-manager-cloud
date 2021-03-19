package com.ht.info.netty.client.instruction;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import com.ht.info.constant.RedisGlobalConstant;
import com.ht.info.entity.BParam;
import com.ht.info.entity.BTelemetryPlan;
import com.ht.info.entity.RTelemetryPlanInstruction;
import com.ht.info.entity.STelemetryPlanInstructionLog;
import com.ht.info.enums.InstructionStatusEnum;
import com.ht.info.netty.client.BaseClient;
import com.ht.info.netty.decoder.BytesToHexDecoder;
import com.ht.info.netty.handler.instruction.BNU1InstructionClientHandler;
import com.ht.info.utils.CalculateUtil;
import com.ht.info.utils.DBUtil;
import com.ht.info.vo.instruction.bnu1.InjectionInstructionFrame;
import com.ht.info.vo.instruction.station.CRTInstructionData;

import cn.hutool.core.thread.ThreadUtil;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.socket.SocketChannel;
import io.netty.handler.codec.string.StringEncoder;
import io.netty.handler.timeout.IdleStateHandler;
import lombok.extern.log4j.Log4j;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-14
 **/

@Log4j
public class BNU1InstructionClient extends BaseClient {
    private static final int satelliteId = 2;
    private Thread instructionSendThead;
    private boolean stopSendThread = false;
    private LinkedList<RTelemetryPlanInstruction> instructionList;
    private final int pollingTime = 500;
    private int resendCount = 0; // 错误重发次数
    private LocalDateTime afterJudgeBeginTime; // 后判开始时间

    public BNU1InstructionClient(String host, int port, String clientDesc) {
    	super(host, port,satelliteId, clientDesc);
        super.handler = new BNU1InstructionClient.SimpleClientInitializer(this);
    }

    protected class SimpleClientInitializer extends ChannelInitializer<SocketChannel> {
        private BNU1InstructionClient client;

        public SimpleClientInitializer(BNU1InstructionClient client) {
            this.client = client;
        }

        @Override
        protected void initChannel(SocketChannel socketChannel) throws Exception {
            // String splitHeader = "1ACFFC1D";
            // ByteBuf buf = Unpooled.copiedBuffer(HexUtil.hexToBytes(splitHeader));//自定义拆包字符
            ChannelPipeline pipeline = socketChannel.pipeline();
            /* 若10s没有触发读，则调用userEventTriggered() */
            pipeline.addLast(new IdleStateHandler(10, 5, 0, TimeUnit.SECONDS));
            pipeline.addLast("encoder", new StringEncoder());
            pipeline.addLast("decoder", new BytesToHexDecoder());
            pipeline.addLast("handler", new BNU1InstructionClientHandler(client, clientDesc));
            // pipeline.addLast(new DelimiterBasedFrameDecoder(1024, buf)); //按照自定义字符去拆包
        }
    }

    /**
     * 获取本圈次指令
     */
    public void getInstructions() {
        /* 查看本次参数接收有无对应圈次 */
        LocalDateTime now = LocalDateTime.now();
        List<BTelemetryPlan> planList = DBUtil.dBUtil.telemetryPlanService.lambdaQuery()
                .between(BTelemetryPlan::getScheduledStartTime, now.minusMinutes(15), now.plusMinutes(15))
                .eq(BTelemetryPlan::getSatelliteId, satelliteId)
                .orderByAsc(BTelemetryPlan::getScheduledStartTime)
                .list();
        if (!planList.isEmpty()) {
            BTelemetryPlan currentPlan = planList.get(0);// 获取当前圈次
            /* 获取当前圈次指令 */
            List<RTelemetryPlanInstruction> instructionList = DBUtil.dBUtil.planInstructionService.lambdaQuery()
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

    public void sendInstructions() {
        /* 检查是否已有相同线程 若有则先停止之前线程 */
        if (this.instructionSendThead != null) {
            this.interruptSendError(this.clientDesc + "过境，指令上注进程开启,待发指令条数:" + (this.instructionList.size() + 1));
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
                
                //#### 需从redis获取  还需要修改
                /* 记录所有遥测参数的最新值
                key-satelliteId，value-Map<paraCode,BParam>  */
                DBUtil.dBUtil.packageService.getMapEntityByCache();
                String satelliteRedisKey =  String.format(RedisGlobalConstant.ALL_SATELLITE_PARAM_KEY, satelliteId);
                if(!DBUtil.dBUtil.redisTemplate.hasKey(satelliteRedisKey)) {
                	break;
                }
                @SuppressWarnings("unchecked")
				Map<Integer, Map<String, BParam>> satelliteParamCacheMap = (Map<Integer, Map<String, BParam>>) DBUtil.dBUtil.redisTemplate.opsForValue().get(satelliteRedisKey);
                Map<String, BParam> paraCodeParamMap = satelliteParamCacheMap.get(satelliteId);

                /* 获取指令 */
                RTelemetryPlanInstruction temp = instructionList.get(0);

                /* 指令前判 */
                String msg = "数据块上注::指令前判\r\n";
                Map<String, String> preJudgeMap = new HashMap<String, String>() {
                    {
                        put("YY005", "1");
                        put("YY006", "1");
                        put("YY013", "1");
                        put("YY014", "1");
                    }
                };
                for (Map.Entry<String, String> entry : preJudgeMap.entrySet()) {
                    String key = entry.getKey();
                    String value = entry.getValue();
                    BParam param = paraCodeParamMap.get(key);
                    if (param == null) {
                        String desc = "前判进行中...";
                        log.info(msg + desc);
                        this.setInstructionStatus(temp, InstructionStatusEnum.PREJUDGE_GOING, desc);
                        ThreadUtil.sleep(this.pollingTime);
                        continue outer;
                    }
                    if (!value.equals(param.getParaValue())) {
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
                CRTInstructionData crt = new CRTInstructionData(new InjectionInstructionFrame(rawContent));
                this.sendData(crt.toString());

                desc = "指令发送成功！";
                log.info(msg + desc);
                this.setInstructionStatus(temp, InstructionStatusEnum.SEND_SUCCESS, desc);

                /* 指令后判 */
                afterJudgeBeginTime = LocalDateTime.now();
                int xs013Save = Integer.parseInt(paraCodeParamMap.get("XS013").getParaValue());
                for (; ; ) {
                    /* 判断当前线程是否已被中断 */
                    if (this.stopSendThread) {
                        continue outer;
                    }
                    /* 限定后判时间在10s内，超时则重发 */
                    if (Duration.between(this.afterJudgeBeginTime, LocalDateTime.now()).toMillis() >= 10000) {
                        /* 断线重连 */
                        super.reconnect();
                        /* 若后判时间超过10s 重新将指令加入发送队列中等待重发 */
                        this.instructionList.push(pop);
                        continue outer;
                    }

                    /* 指令后判 */
                    msg = "数据块上注::指令后判\r\n" + "指令序号为:" + sort + "\r\n指令描述为:" + description + "\r\n";
                    paraCodeParamMap = satelliteParamCacheMap.get(satelliteId);
                    int xs013Temp = Integer.parseInt(paraCodeParamMap.get("XS013").getParaValue());
                    int xs015Temp = Integer.parseInt(paraCodeParamMap.get("XS015").getParaValue());

                    if (xs015Temp == 2) {// 2-无上注指令
                        xs013Save = xs013Temp; // 保存上一帧指令接收计数
                        desc = "等待指令星上后判中...";
                        log.info(msg + desc);
                        this.setInstructionStatus(temp, InstructionStatusEnum.AFTERJUDGE_GOING, desc);
                        ThreadUtil.sleep(this.pollingTime);
                        continue;
                    } else if (xs015Temp == 0) { // 0-上注帧正确
                        LocalDateTime start = LocalDateTime.now();
                        if (CalculateUtil.circleAdd(xs013Save, 1, 256) == xs013Temp) { /* 指令指数+1 */
                            ThreadUtil.sleep(2000);
                            paraCodeParamMap = satelliteParamCacheMap.get(satelliteId);
                            int xs023Temp = Integer.parseInt(paraCodeParamMap.get("XS023").getParaValue());
                            if (xs023Temp == 0) {
                                desc = "指令上注成功";
                                log.info(msg + desc);
                                this.setInstructionStatus(temp, InstructionStatusEnum.HANDLE_SUCCESS, desc);
                            } else {
                                desc = "上注数据块不符合插入规则，跳过当前指令！";
                                log.info(msg + desc);
                                this.setInstructionStatus(temp, InstructionStatusEnum.AFTERJUDGE_ERROR, desc);
                            }
                            break;
                        } else if (xs013Save == xs013Temp) { /* 指令计数没变 */
                            for (; ; ) {
                                paraCodeParamMap = satelliteParamCacheMap.get(satelliteId);
                                xs013Temp = Integer.parseInt(paraCodeParamMap.get("XS013").getParaValue());
                                if (CalculateUtil.circleAdd(xs013Save, 1, 256) == xs013Temp) {
                                    /* 上注成功 */
                                    ThreadUtil.sleep(2000);
                                    paraCodeParamMap = satelliteParamCacheMap.get(satelliteId);
                                    int xs023Temp = Integer.parseInt(paraCodeParamMap.get("XS023").getParaValue());
                                    if (xs023Temp == 0) {
                                        desc = "指令上注成功";
                                        log.info(msg + desc);
                                        this.setInstructionStatus(temp, InstructionStatusEnum.HANDLE_SUCCESS, desc);
                                    } else {
                                        desc = "上注数据块不符合插入规则，跳过当前指令！";
                                        log.info(msg + desc);
                                        this.interruptSendError(msg + desc);
                                    }
                                    break;
                                }
                                LocalDateTime now = LocalDateTime.now();
                                if (Duration.between(start, now).toMillis() > 10000) {/* 指令技术10s都没变 */
                                    desc = "指令上注后指令指数5秒后仍未累加，指令重新发送!";
                                    log.info(msg + desc);
                                    this.setInstructionStatus(temp, InstructionStatusEnum.AFTERJUDGE_ERROR, desc);
                                    instructionList.push(pop);
                                    continue outer;
                                }
                                ThreadUtil.sleep(this.pollingTime);
                            }
                            break;
                        } else { /* 若指令计数不变或加大于1的值 则可能中途插入了多余指令 */
                            desc = "程控指令发送时可能插入多余指令,后续指令停止发送！";
                            log.info(msg + desc);
                            this.setInstructionStatus(temp, InstructionStatusEnum.AFTERJUDGE_ERROR, desc);
                            /* 重发指令 */
                            instructionList.push(pop);
                            ThreadUtil.sleep(this.pollingTime);
                            continue outer;
                        }
                    } else {
                        if (this.resendCount < 3) {
                            ++this.resendCount;
                            /* 重发指令 */
                            instructionList.push(pop);
                            desc = "上注指令结果异常，指令重发！";
                            log.info(msg + desc);
                            this.setInstructionStatus(temp, InstructionStatusEnum.AFTERJUDGE_ERROR, desc);
                        } else { /* 连发3次指令上注结果都是异常 */
                            this.resendCount = 0;
                            /* 停止指令发送 */
                            desc = "上注指令结果异常，且重发超过3次,后续指令停止发送！";
                            log.info(msg + desc);
                            this.setInstructionStatus(temp, InstructionStatusEnum.AFTERJUDGE_ERROR, desc);
                        }
                        continue outer;
                    }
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
        
        Map<Integer, LocalDateTime> currentSatelliteTime = new HashMap<>();
        if (currentSatelliteTime.get(satelliteId) != null) {
            /* 获取指令原始状态 */
            RTelemetryPlanInstruction oldInstruction = DBUtil.dBUtil.planInstructionService.getById(instructionId);
            Integer oldStatus = oldInstruction.getStatus() == null ? 0 : oldInstruction.getStatus();
            String oldStatusDesc = oldInstruction.getStatusDesc() == null ? "" : oldInstruction.getStatusDesc();
            if (!newStatus.equals(oldStatus)) {
                /* 插入指令变更日志 */
                STelemetryPlanInstructionLog instructionLog = new STelemetryPlanInstructionLog();
                instructionLog.setOldValue(oldStatus);
                instructionLog.setOldDesc(oldStatusDesc);
                instructionLog.setNewValue(newStatus);
                instructionLog.setNewDesc(desc);
                instructionLog.setSatelliteTime(currentSatelliteTime.get(satelliteId));
                instructionLog.setInsertTime(LocalDateTime.now());
                instructionLog.setInstructionId(instructionId);
                instructionLog.setSatelliteId(satelliteId);
                DBUtil.dBUtil.instructionLogService.saveIntoPartition(instructionLog);
            }
        }
        /* 变更指令表中当前指令状态 */
        DBUtil.dBUtil.planInstructionService.lambdaUpdate()
                .eq(RTelemetryPlanInstruction::getId, instructionId)
                .set(RTelemetryPlanInstruction::getStatus, newStatus)
                .set(RTelemetryPlanInstruction::getUpdateTime, LocalDateTime.now())
                .set(RTelemetryPlanInstruction::getStatusDesc, desc).update();
    }
}
