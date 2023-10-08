package com.ht.cloud.model.entity;

import cn.hutool.core.date.DatePattern;
import com.baomidou.mybatisplus.annotation.TableField;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
public class SParadata implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;

    @JsonFormat(pattern = DatePattern.NORM_DATETIME_MS_PATTERN)
    private LocalDateTime stmStime;

    @JsonFormat(pattern = DatePattern.NORM_DATETIME_MS_PATTERN)
    private LocalDateTime stmItime;

    private String stmCode;

    private Double stmBin;

    private Double stmValue;

    private Integer stmFlag;

    @TableField(exist = false)
    private List<Integer> index;

    @TableField(exist = false)
    private String codeDesc;

    @TableField(exist = false)
    private String valueDesc;

    /**
     * 卫星描述
     */
    @TableField(exist = false)
    private String satelliteDesc;

    /**
     * 参数分组
     */
    @TableField(exist = false)
    @JsonIgnoreProperties("paraDataGroup")
    private Map<String,SParadata> paraDataGroup = new HashMap<>();
}
