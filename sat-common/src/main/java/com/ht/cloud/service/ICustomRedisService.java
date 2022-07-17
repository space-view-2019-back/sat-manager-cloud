package com.ht.cloud.service;

import com.ht.cloud.entity.*;
import com.ht.cloud.exception.ParamDataNullException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: redis操作Service
 * @author: JiachengLai
 * @create: 2022-06-20
 **/

public interface ICustomRedisService extends IRedisService {

    /**
     * 获取BSatellite
     */
    BSatellite getSatellite(Long satelliteId);

    /**
     * 获取某颗星的所有自定义参数
     */
    List<BCustomizedParam> getBCustomizedParams(Long satelliteId);

    /**
     * 获取BParam
     */
    BParam getBParam(Long satelliteId, String paramCode);

    /**
     * 获取BParamData
     */
    BParamData getBParamData(Long satelliteId, String paramCode);

    /**
     * 获取BParamData
     */
    BParamData getBParamData(BParam param);

    /**
     * 获取BParamData
     */
    BParamData getBParamData(Long paramId);

    /**
     * 获取延遥BParamData（主要用于计算延遥的关联计算参数，例如温度）
     */
    BParamData getDelayedBParamData(BParam param);

    /**
     * 获取延遥BParamData
     */
    BParamData getDelayedBParamData(Long paramId);

    /**
     * 获取遥测参数工程值
     */
    Double getParamValue(Long satelliteId, String paramCode);

    /**
     * 获取遥测参数工程值严格模式，值为空直接抛异常
     */
    Double getParamValueStrictly(Long satelliteId, String paramCode) throws ParamDataNullException;

    /**
     * 获取遥测解析BParamData（自定义遥测参数组装时使用，在遥测解析时置入）
     */
    BParamData getTelemetryParamData(Long paramId);

    /**
     * 获取遥测解析BParamData（自定义遥测参数组装时使用，在遥测解析时置入）
     */
    BParamData getTelemetryParamData(Long satelliteId, String paramCode);

    /**
     * 获取遥测解析参数工程值（自定义遥测参数组装时使用，在遥测解析时置入）
     */
    Double getTelemetryParamValue(Long satelliteId, String paramCode);

    /**
     * 获取遥测解析参数工程值（自定义遥测参数组装时使用，在遥测解析时置入）
     */
    Double getTelemetryParamValueStrictly(Long satelliteId, String paramCode) throws ParamDataNullException;

    /**
     * 获取遥测帧解析规则
     */
    BTelemetryFormat getTelemetryFormat(Long satelliteId);

    /**
     * 根据遥测包代号获取遥测包参数
     */
    List<BParam> getPkgParams(Long satelliteId, String pkgCode);

    /**
     * 获取卫星实遥星时
     */
    LocalDateTime getSatelliteTime(Long satelliteId);
}