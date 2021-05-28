package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.util.List;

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
public class SMenu implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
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
     * 用户id
     */
    @TableField(exist = false)
    private Long userId;


}
