package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.ht.cloud.model.enums.PermissionApplyStatusEnum;
import com.ht.cloud.model.enums.PermissionApplyTypeEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 *
 * </p>
 *
 * @author wh
 * @since 2022-06-10
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BPermissionApplication implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 申请类型，1-角色 2-卫星/参数 3-资源
     */
    private PermissionApplyTypeEnum applyType;

    /**
     * 申请用户id，对应s_user表
     */
    private Long applyUserId;

    /**
     * 申请描述
     */
    private String applyDesc;

    /**
     * 申请时间
     */
    private LocalDateTime applyTime;

    /**
     * 审批用户id，对应s_user表
     */
    private Long handleUserId;

    /**
     * 审批描述
     */
    private String handleDesc;

    /**
     * 审批时间
     */
    private LocalDateTime handleTime;

    /**
     * 当前状态，0-审批中 1-部分同意 2-同意 3-拒绝 4-撤销
     */
    private PermissionApplyStatusEnum handleStatus;
    
    /**
     * 申请人
     */
    @TableField(exist = false)
    private String username;

}
