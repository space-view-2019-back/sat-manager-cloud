package com.ht.cloud.model.entity;


import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * @author WangHuan
 * @date 2021年4月16日
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RSatelliteDingRobot implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 对应satellite表主键
     */
    private Long satelliteId;

    /**
     * 钉钉机器人ID
     */
    private Long dingRobotId;
    
    @TableField(exist = false)
    private BDingTalkRobot  robotInfo;

    @TableField(exist = false)
    private BSatellite satellite;
}
