package com.ht.cloud.bo.pkg;

import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.BSatellite;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2021-01-08
 **/

@Data
public abstract class BaseTelemetryPackage {
    /**
     * 所属卫星
     */
    protected BSatellite satellite;

    /**
     * 当前包对应星上时间
     */
    protected LocalDateTime satelliteTime;

    /**
     * 当前包对应插入时间
     */
    protected LocalDateTime insertTime;

    /**
     * 任务id
     */
    protected Long taskId;

    /**
     * 是否解析包中遥测参数
     */
    protected Boolean unpackParam;

    /**
     * 解析遥测包内的遥测参数
     */
    abstract BPackageData unpack();
}
