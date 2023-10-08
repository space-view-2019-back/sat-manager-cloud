package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.ht.cloud.model.enums.UserPermissionModifyTypeEnum;
import com.ht.cloud.model.enums.UserPermissionTypeEnum;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
@Data
@Builder
@EqualsAndHashCode(callSuper = false)
public class RUserPermission implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 用户id
     */
    private Long userId;

    /**
     * 1-资源 2-卫星 3-参数
     */
    private UserPermissionTypeEnum type;

    /**
     * 资源id/参数id
     */
    private Long typeDesc;

    /**
     * 卫星id，对应b_satellite表
     */
    private Long satelliteId;

    /**
     * 1-添加 2-删除 3-替换
     */
    private UserPermissionModifyTypeEnum modifyType;


}
