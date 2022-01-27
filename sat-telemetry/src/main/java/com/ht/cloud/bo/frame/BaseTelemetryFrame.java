package com.ht.cloud.bo.frame;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * @program: sat_manager
 * @description: 遥测帧接口
 * @author: JiachengLai
 * @create: 2021-01-07
 **/
@Slf4j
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
     * 缓存遥测帧数据
     */
    public abstract void cacheTelemetryFrame();

    /**
     * 输出遥测帧解析出的遥测包
     */
    public abstract void printTelemetryPackages();

    /**
     * 将遥测参数发送到MQ用于健康判读与入库
     *
     * @param paramDataList 待发送的遥测参数List
     */
    public abstract void sendParamDataToMQ(BFrameData frameData, List<BParamData> paramDataList);

    /**
     * 校验遥测帧是否重复
     * true-重复 false-不重复
     *
     * @param satelliteId 卫星ID
     * @param frame       遥测帧内容
     */
    public Boolean isDuplicated(Long satelliteId, String frame) {
        Object unpackedFlag = ServiceUtil.serviceUtil.redisService.hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_UNPACKED_FRAME, satelliteId), frame);
        int frameExpireTime = Integer.parseInt(ServiceUtil.serviceUtil.redisService.get(RedisGlobalConstant.STRING_SMC_TELEMETRY_FRAME_EXPIRE_TIME).toString());
        if (ObjectUtil.isNotNull(unpackedFlag)) {
            /* 重新计时 */
            ServiceUtil.serviceUtil.redisService.hSet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_UNPACKED_FRAME, satelliteId), frame, 1, frameExpireTime);
            return true;
        }
        /* 记录已解析帧 */
        ServiceUtil.serviceUtil.redisService.hSet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_UNPACKED_FRAME, satelliteId), frame, 1, frameExpireTime);
        return false;
    }

}
