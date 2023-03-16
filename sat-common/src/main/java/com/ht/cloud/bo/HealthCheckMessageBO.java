package com.ht.cloud.bo;

import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 遥测数据MQ信息对象体
 * @author: JiachengLai
 * @create: 2022-01-27
 **/

@Data
@AllArgsConstructor
@NoArgsConstructor
public class HealthCheckMessageBO {
    /**
     * 卫星id
     */
    private Long satelliteId;

    /**
     * 遥测帧数据（传递用于遥测帧星时校准后入库）
     */
    private BFrameData frameData;

    /**
     * 遥测包数据
     */
    private List<BPackageData> packageDataList;

    /**
     * 延时遥测包数据
     */
    private List<BPackageData> delayedPackageDataList;

    /**
     * 遥测帧实遥星时
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private LocalDateTime satelliteTime;

    /**
     * 遥测帧插入时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss.SSS")
    private LocalDateTime frameInsertTime;

    /**
     * 遥测解析配置
     */
    @TableField(exist = false)
    private TelemetryParseConfig parseConfig;

}
