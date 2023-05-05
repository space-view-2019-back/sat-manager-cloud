package com.ht.cloud.dto.ins;

import cn.hutool.core.date.DatePattern;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.dto.PageDTO;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class InsJoinParamDTO extends PageDTO<RTelemetryPlanInstruction> {

    private static final long serialVersionUID = 1L;

    /**
     * 主关联(卫星ID_指令ID)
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
