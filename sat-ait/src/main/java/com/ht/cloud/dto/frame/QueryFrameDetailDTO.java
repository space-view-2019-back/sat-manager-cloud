package com.ht.cloud.dto.frame;

import cn.hutool.core.date.DatePattern;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import org.apache.tomcat.jni.Local;

import javax.validation.constraints.NotEmpty;
import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class QueryFrameDetailDTO{

    private static final long serialVersionUID = 1L;

    /**
     * 卫星ID
     */
    @NotEmpty(message = "卫星ID必传")
    private Long satelliteId;

    private String frameId;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    @NotEmpty(message = "遥测帧时间必传")
    private LocalDateTime frameTime;
}
