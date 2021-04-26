package com.ht.cloud.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.ht.cloud.entity.SMenu;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;
@Data
@EqualsAndHashCode(callSuper = false)
public class MenuBO {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_UUID)
    private Long id;

    /**
     * 菜单父节点id
     */
    private Long parentId;

    /**
     * 菜单名称
     */
    private String name;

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

    /*========================以下为自定义参数========================*/
    /**
     * children menu
     */
    @TableField(exist = false)
    private List<SMenu> children;
    /**
     * children menu
     */
    @TableField(exist = false)
    private Long userId;
}
