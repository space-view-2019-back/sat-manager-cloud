package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RUserParam implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * user表id
     */
    private Long userId;

    /**
     * 用户订阅卫星参数ID
     */
    private Long paramId;

    /**
     * 用户订阅卫星id
     */
    private Long satelliteId;

    /**
     * 是否推送卫星过境信息
     */
    private Boolean isSatelliteEntryReminder;

    /**
     * 是否推送参数报警信息
     */
    private Boolean isParamErrorAlarm;

    /**
     * 是否推送参数规则变动信息
     */
    private Boolean isParamRulePush;

    @TableField(exist = false)
    private String mobile;

}
