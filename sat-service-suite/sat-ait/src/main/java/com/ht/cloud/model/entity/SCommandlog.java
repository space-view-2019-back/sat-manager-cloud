package com.ht.cloud.model.entity;

import cn.hutool.core.date.DatePattern;
import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * <p>
 * 
 * </p>
 *
 * @author wang
 * @since 2022-11-18
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SCommandlog implements Serializable {

    private static final long serialVersionUID = 1L;

    private String scId;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_MS_PATTERN, timezone = "GMT+8")
    private LocalDateTime scTime;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = DatePattern.NORM_DATETIME_MS_PATTERN, timezone = "GMT+8")
    private LocalDateTime scItime;

    private String scUser;

    private String scScode;

    private String scSname;

    private String scOneclass;

    private String scTwoclass;

    private String scBin;

    private Integer scLen;

    private Integer scResult;

    private String scPrej;

    private String scNexj;

    /**
     * 卫星
     */
    @TableField(exist = false)
    private String satelliteDesc;

    /**
     * 参数分组
     */
    @TableField(exist = false)
    private Map<String,SParadata> paraDataGroup = new HashMap<>();

}
