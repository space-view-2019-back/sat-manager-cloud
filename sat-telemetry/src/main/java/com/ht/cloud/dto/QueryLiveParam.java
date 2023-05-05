package com.ht.cloud.dto;

import cn.hutool.core.date.DatePattern;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.enums.QueryParamTypeEnum;
import com.ht.cloud.enums.QueryTimeTypeEnum;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
public class QueryLiveParam {

    /**
     * 参数ID   1,2,3_AS_YY_YY001
     */
    @NotEmpty(message = "参数ID必填")
    private List<String> paramIds;

    /**
     * 参数类型 1-全部类型 2-实时遥测参数 3-延时遥测参数
     */
    @NotNull(message = "参数类型必填")
    private QueryParamTypeEnum paramType;

    /**
     * 查询时间类型 1-星上时间 2-插入时间
     */
    @NotNull(message = "查询时间类型必填")
    private QueryTimeTypeEnum timeType;

    /**
     * 开始时间必填
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    @NotNull(message = "开始时间必填")
    private LocalDateTime startTime;


    /**
     * 结束时间必填
     */
    @NotNull(message = "结束时间必填")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    private LocalDateTime endTime;


    /**
     * 是否关联指令查询（queryForTable接口用）
     */
    private boolean showInstructionInfo;


    /**
     * 是否显示精确的星上时间（星时根据毫秒值聚合）
     */
    private boolean accurateSatelliteTime = false;
}