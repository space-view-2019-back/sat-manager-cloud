package com.ht.cloud.bo.param;

import cn.hutool.core.date.DatePattern;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.enums.ReportCycleTypeEnum;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
public class ReportQueryBO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "卫星ID必填")
    private Long satelliteId;

    @NotNull(message = "周期必填")
    private ReportCycleTypeEnum cycleType;

    /**
     * 类型为轨道是，缓存当前值
     */
    private Integer orbitCycle;

    @NotNull(message = "开始时间必填")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间必填")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    private LocalDateTime endTime;

    private Boolean delayFlag;
    @NotNull(message = "时间类型必填")
    private Integer timeType;

    @NotEmpty(message = "参数必填")
    private List<ReportParamQueryBO> paramList = new ArrayList<>();

    public ReportQueryBO(LocalDateTime startTime, LocalDateTime endTime,ReportCycleTypeEnum cycleType) {
        this.startTime = startTime;
        this.endTime = endTime;
        this.cycleType = cycleType;
    }
}
