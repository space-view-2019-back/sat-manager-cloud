package com.ht.cloud.model.dto.ins;

import cn.hutool.core.date.DatePattern;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.model.dto.PageDTO;
import com.ht.cloud.model.dto.QueryParamDataDTO;
import com.ht.cloud.model.entity.RTelemetryPlanInstruction;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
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
public class InsJoinParamDTO extends PageDTO<RTelemetryPlanInstruction> {

    private static final long serialVersionUID = 1L;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @NotEmpty(message = "主关联ID必传")
    private List<Long> mainList;

    /**
     * 被关联（卫星ID_参数ID）
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @NotEmpty(message = "被关联ID必传")
    private List<Long> subList;

    /**
     * 开始时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @NotNull
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @NotNull
    private LocalDateTime endTime;

    /**
     * 关联时间
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Max(value = 180)
    @Min(value = 1)
    private Integer joinTime = 30;


    public QueryParamDataDTO transQuery(LocalDateTime startTime, LocalDateTime endTime) {
        return new QueryParamDataDTO(subList, startTime, endTime);
    }

}
