package com.ht.cloud.model.dto.frame;

import cn.hutool.core.date.DatePattern;
import com.fasterxml.jackson.annotation.JsonFormat;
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
public class QueryFrameDetailDTO {
    private static final long serialVersionUID = 1L;

    @NotNull(message = "卫星ID必传")
    private Long satelliteId;

    @NotNull(message = "遥测帧ID必传")
    private Long sdGuid;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_MS_PATTERN)
    @NotNull(message = "遥测帧时间必传")
    private LocalDateTime sdItime;
}
