package com.ht.cloud.bo.pkg;

import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.vo.TelemetryParseConfig;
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
    protected BSatellite satellite;               // 所属卫星
    protected TelemetryParseConfig parseConfig;     // 解析配置

    /**
     * 解析遥测包内的遥测参数
     */
    abstract BPackageData unpack(LocalDateTime paramInsertTime);
}
