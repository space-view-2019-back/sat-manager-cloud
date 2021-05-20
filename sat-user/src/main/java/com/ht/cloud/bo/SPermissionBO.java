package com.ht.cloud.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 * 
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SPermissionBO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 归属菜单ID
     */
    private Long menuId;

    /**
     * 权限的代码/通配符,对应代码中@RequiresPermissions 的value
     */
    private String permissionCode;

    /**
     * 本权限的中文释义
     */
    private String permissionName;

    /**
     * 是否本菜单必选权限, 1.必选 2非必选 通常是"列表"权限是必选
     */
    private Boolean requiredPermission;

    /**
     * 菜单父节点id
     */
    private Long parentId;

    /**
     * 菜单名称
     */
    private String menuName;

    /**
     * 菜单URL
     */
    private String url;

    /**
     * 菜单显示顺序
     */
    private Integer sort;

    /**
     * 菜单icon
     */
    private String icon;

    /**
     * 菜单状态 true-启用 false-停用
     */
    private Boolean status;

}
