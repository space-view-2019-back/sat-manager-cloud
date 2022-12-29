package com.ht.cloud.service;

import com.ht.cloud.entity.BCustomizedParam;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.exception.ParamDataNullException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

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
     * 获取key-paramId value-BParam对象的Map
     */
    Map<Long, BParam> getIdBParamMap();

    /**
     * 获取BParam
     */
    BParam getBParam(Long paramId);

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
     * 根据遥测包代号获取遥测包参数
     */
    List<BParam> getPkgParams(Long satelliteId, String pkgCode);

    /**
     * 获取卫星实遥星时
     */
    LocalDateTime getSatelliteTime(Long satelliteId);

    /**
     * 获取卫星延时星时
     */
    LocalDateTime getDelayedSatelliteTime(Long satelliteId);
}