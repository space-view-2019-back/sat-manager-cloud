package com.ht.cloud.model.dto;

import cn.hutool.core.date.DatePattern;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class QueryPkgParamDTO {

    private static final long serialVersionUID = 1L;

    /**
     * 卫星ID
     */
    @NotNull(message = "卫星ID必传")
    private Long satelliteGuid;

    @NotNull(message = "遥测帧ID必传")
    private Long sdGuid;

    /**
     * 包时
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_MS_PATTERN, timezone = "GMT+8")
    @NotNull(message = "包时必传")
    private LocalDateTime pkgTime;

    @NotBlank(message = "包代号必传")
    private String pkgCode;

}
