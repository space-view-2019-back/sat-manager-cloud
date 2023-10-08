package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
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
 * @author WangHuan
 * @since 2021-04-19
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SServiceLog implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 微服务名称
     */
    private String service;

    /**
     * 日志类型
     */
    private Integer type;

    /**
     * 日志类型关联ID
     */
    private Long typeInfo;

    /**
     * 日志内容
     */
    private String content;


    /**
     * 卫星ID
     */
    private Long satelliteId;

    /**
     * 插入时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime insertTime;

    /**
     * 创建人s_user表ID
     */
    private Long operateUserId;

    /**
     * telemetry_plan表ID
     */
    private Long telemetryPlanId;
    /**
     * 卫星英文名
     */
    @TableField(exist = false)
    private String enName;
    /*==================自定义参数=================*/
    /**
     * 日志类型关联实体类
     */
    @TableField(exist = false)
    private Object typeInfoObject;

    /**
     * 遥测日志类型对象
     */
    @TableField(exist = false)
    private BTelemetryPlan telemetryPlan;

    /**
     * 操作人对象
     */
    @TableField(exist = false)
    private SUser user;

    /**
     * 卫星对象
     */
    @TableField(exist = false)
    private BSatellite satellite;

    /**
     * 需要查询的表名
     */
    @TableField(exist = false)
    private String businessTableName;
}
