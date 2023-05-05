package com.ht.cloud.bo.param;

import cn.hutool.core.date.DatePattern;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.enums.ReportCycleTypeEnum;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class SaveReportQueryBO implements Serializable {

    private static final long serialVersionUID = 1L;

    @NotNull(message = "卫星ID必填")
    private Long satelliteId;

    @NotEmpty(message = "参数必填")
    private List<ReportParamQueryBO> paramList;
}
