package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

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
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class RRoleResource implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 角色id，对应r_role表
     */
    private Long roleId;

    /**
     * 资源id，对应s_menu_resource表
     */
    private Long resourceId;

    public RRoleResource(Long roleId, Long resourceId) {
        super();
        this.roleId = roleId;
        this.resourceId = resourceId;
    }

}
