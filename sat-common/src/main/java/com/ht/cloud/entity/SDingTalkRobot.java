package com.ht.cloud.entity;

import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author Wh
 * @since 2021-03-18
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SDingTalkRobot implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 机器人webhook
     */
    private String webhook;

    /**
     * 机器人自签key
     */
    private String signKey;

    /**
     * 备注
     */
    private String remark;
    
    /**
     * 默认普通信息0
     * 紧急信息1 ，需要@相关负责人
     */
    private Integer level;

    /**
     * 状态  f 关闭 t 开启
     */
    private Boolean status;
    
    /**
     * 卫星ID
     */
    @TableField(exist = false)
    private Long satelliteId;

}
