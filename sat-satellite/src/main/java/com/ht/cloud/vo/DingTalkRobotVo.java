package com.ht.cloud.vo;

import java.io.Serializable;

import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BDingTalkRobot;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 
 * @author WangHuan
 * @date 2021年4月16日
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class DingTalkRobotVo extends BDingTalkRobot implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 卫星信息
     */
    private BSatellite satellite;

}
