package com.ht.cloud.entity;

import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.ht.cloud.enums.UserStatusEnum;

import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author wh
 * @since 2022-05-26
 */
@Data
@Builder
@EqualsAndHashCode(callSuper = false)
public class RUserRole implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 用户id，对应s_user表
     */
    private Long userId;

    /**
     * 角色id，对应r_role表
     */
    private Long roleId;

    /**
     * 用户角色状态，1-正常 2-审核中
     */
    private UserStatusEnum status;


}
