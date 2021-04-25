package com.ht.cloud.vo;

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
public class SLoadTaskVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 任务开始时间
     */
    private LocalDateTime startTime;

    /**
     * 任务结束时间
     */
    private LocalDateTime endTime;

    /**
     * 任务类型 4遥感 5气象
     */
    private Integer planType;

    
    /**
     * 对应satellite表主键
     */
    private Long satelliteId;
    
    /**
     * 需求类型：emergency 应急 cycle 周期  单次Single
     */
    private String demandType;

    /**
     * 需求等级 值越大等级越高
     */
    private Integer demandLevel;

    /**
     * 需求区域
     */
    private String demandRegion;

    /**
     * 描述
     */
    private String description;

    
    /**
     * 任务需求参数列表
     */
    @TableField(exist = false)
    List<LoadAttributeBo> attributeList;

}
