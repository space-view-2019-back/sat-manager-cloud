package com.ht.cloud.bo.pkg;

import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2021-01-08
 **/

public abstract class BaseTelemetryPackage {

    /**
     * 解析遥测包内的遥测参数
     */
    abstract List<BParamData> unpack(LocalDateTime paramInsertTime);

    /**
     * 获取源码值
     */
    abstract String getRawValue(BParam param);

    /**
     * 获取工程值(未经过procId处理前的工程值)
     *
     * @param param    BParam对象
     * @param rawValue 16进制的源码值
     */
    abstract Double getUnhandledParamValue(BParam param, String rawValue);

    /**
     * 获取工程值
     *
     * @param param               BParam对象
     * @param unhandledParamValue 16进制的源码值
     */
    abstract Double getParamValue(BParam param, Double unhandledParamValue);

    /**
     * 获取带描述的工程值
     *
     * @param param      BParam对象
     * @param paramValue 工程值
     */
    abstract String getParamValueDesc(BParam param, Double paramValue);
}
