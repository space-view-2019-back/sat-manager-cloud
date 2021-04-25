package com.ht.cloud.entity;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.ht.cloud.bo.LoadAttributeBo;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-09
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SLoadPlan implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 插入时间
     */
    private LocalDateTime insertTime;

    /**
     * 任务计划开始时间
     */
    private LocalDateTime startTime;

    /**
     * 任务计划结束时间
     */
    private LocalDateTime endTime;

    /**
     * 任务实际开始时间
     */
    private LocalDateTime actualStartTime;

    /**
     * 任务实际结束时间
     */
    private LocalDateTime actualEndTime;

    /**
     * 数据可用状态 0：不可用 1：可用
     */
    private Integer dataUsable = 0;

    /**
     * 数据获取状态 0：未获取 1：已获取
     */
    private Integer dataAchieve = 0;

    /**
     * 描述
     */
    private String description;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 更新人ID 
     */
    private Long updateBy;

    /**
     * 状态 0：未开始 1：处理中   2:已完成
     */
    private Integer status;
    	
    /**
     * 载荷任务需求  s_load_task ID
     */
    private Long taskId;
    
    /**
     * 任务类型 4遥感 5气象
     */
    private Integer planType;

    
    /**
     * 任务计划参数列表
     */
    @TableField(exist = false)
    List<LoadAttributeBo> attributeList;

}
