package com.ht.cloud.model.dto.param;

import cn.hutool.core.date.DatePattern;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.model.dto.PageDTO;
import com.ht.cloud.model.entity.RTelemetryPlanInstruction;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ParamJoinParamDTO extends PageDTO<RTelemetryPlanInstruction> {

    private static final long serialVersionUID = 1L;

    /**
     * 主关联（卫星ID_参数ID）
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @NotNull(message = "主关联ID必传")
    private List<String> mainList;

    /**
     * 被关联（卫星ID_参数ID）
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @NotNull(message = "被关联ID必传")
    private List<String> subList;

    /**
     * 开始时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private LocalDateTime  endTime;

    /**
     * 关联时间
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Max(value = 6000,message = "关联时间长度(1-6000))")
    @Min(value = 1,message = "关联时间长度(1-6000))")
    private Integer  joinTime;

}
