package com.ht.cloud.controller;

import java.util.List;

import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.TelemetryUtil;
import com.ht.cloud.utils.ThreadUtil;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description: 遥测帧相关Controller
 * @author: JiachengLai
 * @create: 2021-03-16
 **/

@Slf4j
@RestController
@RequestMapping("/telemetry")
public class TelemetryController {
    @Autowired
    private IDEnumerateService enumerateService;
    
    @Autowired
    private IBSatelliteService satelliteService;
    
    /**
     * 回放遥测帧
     * @param frameData             回放数据
     * @param interval              回放间隔
     * @param telemetryPlanId       圈次ID
     * @param satelliteId           卫星ID
     * @return
     */
    @RequestMapping(value = "/replayTelemetry", method = RequestMethod.POST)
    public CommonResponse<String> replayTelemetry(@RequestParam("frameData") String frameData,
        @RequestParam("telemetryPlanId") Long telemetryPlanId, @RequestParam("frameData") Integer interval,
        @RequestParam("satelliteId") Long satelliteId) {
        BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).one();
        if (null == satellite) {
            return CommonResponse.error("卫星ID错误！");
        }
        String regex = "1ACFFC1D\\w{1016}";
        List<String> telemetryFrameList = TelemetryUtil.getFrameListByTcpData(regex, frameData);
        if (telemetryFrameList.isEmpty()) {
            return CommonResponse.error("遥测帧不能为空！！！");
        }
        /* 开始回放 */
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            try {
                DEnumerate enumerate = enumerateService.lambdaQuery()
                    .eq(DEnumerate::getLabel, "TelemetryPlaybackPushMessage").eq(DEnumerate::getStatus, 1).one();
                Boolean needPushMessage = false;
                if (null != enumerate) {
                    needPushMessage = Boolean.valueOf(enumerate.getValue());
                }
                for (String telemetryFrame : telemetryFrameList) {
                    ThreadUtil.safeSleep(interval);
                    TcpDataMessage tcpData =
                        new TcpDataMessage(satelliteId, telemetryFrame, telemetryPlanId, needPushMessage);
                    String message = JacksonUtil.toJsonString(tcpData);
                    String hashKey = String.valueOf(IdUtil.getSnowflake(1, 1).nextId());
                    ServiceUtil.serviceUtil.rocketMQTemplate.asyncSendOrderly(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG,
                        message, hashKey, new SendCallback() {
                            @Override
                            public void onSuccess(SendResult sendResult) {
                                // 发送失败
                                if (!SendStatus.SEND_OK.equals(sendResult.getSendStatus())) {
                                    log.error("参数{}发送给遥测解析MQ失败！", message);
                                }
                            }
                            @Override
                            public void onException(Throwable e) {

                            }
                        });
                }
            } catch (Exception e) {
                log.error("数据回放遥测帧处理异常", e);
            }
        });
        return CommonResponse.success("正在回放 --" + satellite.getCnName());
    }
  
}
