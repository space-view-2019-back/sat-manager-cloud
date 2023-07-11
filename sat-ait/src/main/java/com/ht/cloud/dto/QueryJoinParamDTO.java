package com.ht.cloud.dto;

import cn.hutool.core.date.DatePattern;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.entity.SCommandlog;
import com.ht.cloud.vo.CmdLogJoinParamVO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class QueryJoinParamDTO extends PageDTO<CmdLogJoinParamVO> {

    private static final long serialVersionUID = 1L;

    /**
     * 主关联
     */
    @NotNull(message = "主关联ID必传")
    private List<String> mainGuidList;

    /**
     * 被关联
     */
    @NotNull(message = "被关联ID必传")
    private List<String> subGuidList;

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

    /**
     * 关联时间
     */
    @Max(value = 6000,message = "关联时间长度(1-6000))")
    @Min(value = 1,message = "关联时间长度(1-6000))")
    private Integer  joinTime;

}
