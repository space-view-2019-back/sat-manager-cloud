package com.ht.cloud.vo;

import com.ht.cloud.entity.BTelemetryPlan;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ParamTotalVo{

    /**
     * 正常
     */
    private Integer normalCount;

    /**
     * 警告
     */
    private Integer warningCount;

    /**
     * 异常
     */
    private Integer exceptionCount ;

    /**
     * 错误
     */
    private Integer errorCount;

}
