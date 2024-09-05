package com.ht.cloud.model.entity;

import cn.hutool.core.date.DatePattern;
import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SDatablock implements Serializable {

    private static final long serialVersionUID = 1L;

    private String guId;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_MS_PATTERN, timezone = "GMT+8")
    private LocalDateTime sdStime;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_MS_PATTERN, timezone = "GMT+8")
    private LocalDateTime sdItime;

    private String sdBin;

    private Integer sdLen;

    private String sdDsrc;

    private String sdCrcresult;

    //############
    @TableField("SD_GUID")
    private Long sdGuid;

    //############
    @TableField("SD_FrameCnt")
    private Long count;

    //############
    @TableField("SD_STARTIME")
    private Long time;

    //############
    @TableField("SD_Flag")
    private Integer flag;

    @TableField(exist = false)
    private List<STmpkgblock> pkgList;

    /**
     * 卫星
     */
    @TableField(exist = false)
    private Object satelliteDesc;

    @TableField(exist = false)
    private Long satelliteId;

    //############
    @TableField(exist = false)
    private boolean isError;

    public boolean isError() {
        return "异常".equals(sdCrcresult);
    }
}
