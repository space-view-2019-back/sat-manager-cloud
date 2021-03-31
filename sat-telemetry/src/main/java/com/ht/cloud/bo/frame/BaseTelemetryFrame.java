package com.ht.cloud.bo.frame;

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
    abstract void unpack() throws Exception;

    /**
     * 根据正则提取字段
     */
    abstract void extract();

    /**
     * 有时候无法判断数据到底是加密的还是解密的，需要配合校验数据正确性才能判断出来
     */
    abstract void decryptAndVerify();

    /**
     * 遥测帧解扰（去双字节异或加扰处理等）
     */
    abstract void decrypt();

    /**
     * 校验数据正确性
     */
    abstract boolean verify();

    /**
     * 获取用于计算checkSum的数据
     */
    abstract void getCalcCheckSumData();

    /**
     * 计算checkSum确认数据完整性正确性
     */
    abstract void calcCheckSum();

    /**
     * 判断遥测帧连续性
     */
    abstract boolean isContinuous();

    /**
     * 当遥测帧连续时进行操作
     */
    abstract void doIfContinuous();

    /**
     * 判断帧数据域中是否无数据包
     */
    abstract boolean isPackageDataEmpty();

    /**
     * 获取遥测帧中遥测包
     */
    abstract void getTelemetryPackage();

    /**
     * 持久化遥测帧数据
     */
    abstract void saveTelemetryFrame();

    /**
     * 缓存遥测帧数据
     */
    abstract void cacheTelemetryFrame();

    /**
     * 输出遥测帧解析出的遥测包
     */
    abstract void printTelemetryPackages();
}
