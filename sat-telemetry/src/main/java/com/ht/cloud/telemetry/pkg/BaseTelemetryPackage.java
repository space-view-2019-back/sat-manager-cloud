package com.ht.cloud.telemetry.pkg;

import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.DelayFlagEnum;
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
     * 包数据域(hex)
     */
    protected String data;

    /**
     * 延遥标志
     */
    protected DelayFlagEnum delayFlag;

    /**
     * 遥测包正确性标志
     */
    protected Boolean valid;

}
