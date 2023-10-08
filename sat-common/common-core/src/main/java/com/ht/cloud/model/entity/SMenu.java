package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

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
public class SMenu implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 父级ID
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
     * 前端组件路径
     */
    private String component;

    /**
     * 菜单显示顺序
     */
    private Integer sort;

    /**
     * 菜单icon
     */
    private String icon;

    /**
     * 前端是否隐藏，true-隐藏 false-显示
     */
    private Boolean hidden;

    /**
     * 菜单状态，true-启用 false-停用
     */
    private Boolean status;

    /**
     * 外链状态，true-是 false-不是
     */
    private Boolean external;

    /**
     * 是否与卫星关联
     */
    private Boolean satelliteRelated = false;

    /**
     * 是否layout内容
     */
    private Boolean layoutContent = false;

    /**
     * 子菜单
     */
    @TableField(exist = false)
    private List<SMenu> children = new ArrayList<>();

    @TableField(exist = false)
    private List<Long> parentIds = new ArrayList<>();

    /**
     * 1 目录
     * 2 菜单
     * 3 资源
     */
    @TableField(exist = false)
    private int type;

    /**
     * 资源标识
     */
    @TableField(exist = false)
    private String code;

    @TableField(exist = false)
    private Boolean require;

    public SMenu(Long id, Long parentId, String name, String url, String code, Integer sort) {
        super();
        this.id = id;
        this.parentId = parentId;
        this.name = name;
        this.url = url;
        this.sort = sort;
        this.type = 3;
        this.code = code;
    }

}
