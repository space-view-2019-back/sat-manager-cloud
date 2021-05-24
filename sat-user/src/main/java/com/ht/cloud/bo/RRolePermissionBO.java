package com.ht.cloud.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

@Data
@EqualsAndHashCode(callSuper = false)
public class RRolePermissionBO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 角色id
     */
    private Long roleId;

    /**
     * 权限id
     */
    private Long permissionId;

    /**
     * 是否有效 true有效  false无效
     */
    private Boolean status;
    /**
     * 角色名
     */
    @TableField(exist = false)
    private String roleName;
    /**
     * 权限的代码/通配符,对应代码中@RequiresPermissions 的value
     */
    @TableField(exist = false)
    private String permissionCode;
    /**
     * 本权限的中文释义
     */
    @TableField(exist = false)
    private String permissionName;

}
