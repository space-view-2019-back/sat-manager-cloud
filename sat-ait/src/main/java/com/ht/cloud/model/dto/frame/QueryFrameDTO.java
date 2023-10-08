package com.ht.cloud.model.dto.frame;

import cn.hutool.core.date.DatePattern;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.model.dto.PageDTO;
import com.ht.cloud.model.entity.SDatablock;
import jakarta.validation.constraints.NotEmpty;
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
public class QueryFrameDTO extends PageDTO<SDatablock> {

    private static final long serialVersionUID = 1L;

    /**
     * 卫星ID
     */
    @NotEmpty(message = "卫星ID必传")
    private List<String> satelliteIdList;

    /**
     * 0x30实时 0x31延时
     */
    private Integer flag;

    /**
     * 是否查询包数据
     */
    private boolean queryPkg;

    /**
     * 开始时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_PATTERN, timezone = "GMT+8")
    private LocalDateTime  endTime;

}
