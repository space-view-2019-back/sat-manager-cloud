package com.ht.cloud.model.entity;

import cn.hutool.core.date.DatePattern;
import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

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
public class STmpkgblock implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;

    //############
    @TableField("ST_GUID")
    private String blockId;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_MS_PATTERN, timezone = "GMT+8")
    private LocalDateTime stStime;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_MS_PATTERN, timezone = "GMT+8")
    private LocalDateTime stItime;

    private String stCode;

    private Integer stFlag;

    private Integer stLen;

    private Integer stTmid;

    private String stBin;

    //############
    @TableField("ST_TMIDResult")
    private Integer stTmidresult;

    /**
     * 包描述
     */
    @TableField(exist = false)
    private Long satelliteGuid;

    /**
     * 包描述
     */
    @TableField(exist = false)
    private Object codeDesc;

    /**
     * 卫星
     */
    @TableField(exist = false)
    private Object satelliteDesc;

    //############
    @TableField(exist = false)
    private boolean isError;

    public void setStTmidresult(Integer stTmidresult) {
        this.stTmidresult = stTmidresult;
        isError = this.stTmidresult == 0;
    }
}
