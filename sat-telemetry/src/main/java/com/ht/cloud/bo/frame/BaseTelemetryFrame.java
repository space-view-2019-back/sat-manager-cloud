package com.ht.cloud.bo.frame;

import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;

import java.util.Collections;
import java.util.HashSet;

/**
 * @program: sat_manager
 * @description: 遥测帧接口
 * @author: JiachengLai
 * @create: 2021-01-07
 **/

public abstract class BaseTelemetryFrame {
    /**
     * 遥测帧解包
     */
    public abstract void unpack() throws Exception;

    /**
     * 根据正则提取字段
     */
    public abstract void extract();

    /**
     * 有时候无法判断数据到底是加密的还是解密的，需要配合校验数据正确性才能判断出来
     */
    public abstract void decryptAndVerify();

    /**
     * 遥测帧解扰（去双字节异或加扰处理等）
     */
    public abstract void decrypt();

    /**
     * 校验数据正确性
     */
    public abstract boolean verify();

    /**
     * 获取用于计算checkSum的数据
     */
    public abstract void getCalcCheckSumData();

    /**
     * 计算checkSum确认数据完整性正确性
     */
    public abstract void calcCheckSum();

    /**
     * 判断遥测帧连续性
     */
    public abstract boolean isContinuous();

    /**
     * 当遥测帧连续时进行操作
     */
    public abstract void doIfContinuous();

    /**
     * 判断帧数据域中是否无数据包WebSocketMessage
     */
    public abstract boolean isPackageDataEmpty();

    /**
     * 获取遥测帧中遥测包
     */
    public abstract void getTelemetryPackage();

    /**
     * 推送遥测帧到前端页面
     */
    public void pushTelemetryFrame(BFrameData frameData) {
        WebSocketMessage message = new WebSocketMessage(WebSocketPushEnum.TELEMETRY_FRAME,
                new HashSet<>(Collections.singletonList(frameData.getSatelliteId().toString()))
                , JacksonUtil.toJsonString(frameData));
        ServiceUtil.serviceUtil.rocketMQTemplate.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, message, new SendCallback() {
            @Override
            public void onSuccess(SendResult sendResult) {

            }

            @Override
            public void onException(Throwable throwable) {

            }
        });
    }

    /**
     * 持久化遥测帧数据
     */
    public abstract void saveTelemetryFrame();

    /**
     * 缓存遥测帧数据
     */
    public abstract void cacheTelemetryFrame();

    /**
     * 输出遥测帧解析出的遥测包
     */
    public abstract void printTelemetryPackages();
}
