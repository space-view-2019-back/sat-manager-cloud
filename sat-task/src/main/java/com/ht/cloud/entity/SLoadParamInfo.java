package com.ht.cloud.entity;

import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;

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
public class SLoadParamInfo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 参数键 eg:create_image_time
     */
    private String paramKey;

    /**
     * 参数描述
     */
    private String paramDesc;
    
    /**
     *  参数值
     */
    private String paramValue;

    /**
     * 任务类型： 4遥感, 5气象
     */
    private Integer planType;

    /**
     * 功能类型： 1任务, 2计划
     */
    private Integer functionType;
    
    /**
     * 关联任务ID
     */
    private Long loadTaskId;


}
