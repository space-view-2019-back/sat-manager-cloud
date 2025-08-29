package com.ht.cloud.model.vo;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.model.bo.OrbitalCtlParamCfg;
import com.ht.cloud.thread.AlnesOrbitControlThread;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Data
@NoArgsConstructor
public class OrbitCtlPlanVO {

    // 电推启动时刻
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    private LocalDateTime electricStartTime;

    // 电推点火开始时刻
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    private LocalDateTime ignitionStartTime;

    // 电推点火结束时刻
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    private LocalDateTime ignitionEndTime;

    private String fileName;
    private String satName;

    public OrbitCtlPlanVO(double electricStartTime, double ignitionStartTime, double ignitionEndTime, OrbitalCtlParamCfg paramCfgBO) {
        this.electricStartTime =  AlnesOrbitControlThread.REFERENCE_TIME_BEIJING.plusSeconds((int)electricStartTime);
        this.ignitionStartTime =  AlnesOrbitControlThread.REFERENCE_TIME_BEIJING.plusSeconds((int)ignitionStartTime);
        this.ignitionEndTime =  AlnesOrbitControlThread.REFERENCE_TIME_BEIJING.plusSeconds((int)ignitionEndTime);
        this.satName = paramCfgBO.getSatName();
        //f)件名称格式为“CXMPYYYYMMDDTHHMMSS.txt”，其中，“X”为卫星编号，“Y、M、D、H、M、S”为电推启动时刻北京时的“年、月、日、时、分、秒”；
        this.fileName = String.format("%sMP%s.txt",this.satName, LocalDateTimeUtil.format(this.electricStartTime,"yyyyMMddHHmmss") );
    }
}