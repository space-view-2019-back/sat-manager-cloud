package com.ht.cloud.bo.pkg;

import com.ht.cloud.entity.BPackageData;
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
    abstract BPackageData unpack(LocalDateTime paramInsertTime);
}
