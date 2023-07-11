package com.ht.cloud.vo;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.entity.SCommandlog;
import com.ht.cloud.entity.SDatablock;
import com.ht.cloud.entity.SParadata;
import lombok.*;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ParamDataTableVO {

    private static final long serialVersionUID = 1L;


    /**
     * 开始时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_MS_PATTERN)
    private LocalDateTime time;

    /**
     * 卫星描述
     */
    private String satelliteDesc;

    /**
     * 参数MAP
     */
    private Map<String, SParadata> paraDataMap;


    /**
     * 指令日志
     */
    private List<SCommandlog> logList;


    @Override
    public String toString() {
        return getSatelliteDesc()+"_"+ LocalDateTimeUtil.format(getTime(),DatePattern.NORM_DATETIME_MS_PATTERN);
    }
}
