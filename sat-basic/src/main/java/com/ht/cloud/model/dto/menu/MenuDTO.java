package com.ht.cloud.model.dto.menu;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MenuDTO {


    /**
     * 主键-雪花算法
     */
    private Long id;

    /**
     * 父级ID
     */
    private Long parentId;

    /**
     * 菜单名称
     */
    @NotBlank(message = "菜单名称不能为空")
    private String name;

    /**
     * 菜单URL
     */
    @NotBlank(message = "菜单URL不能为空")
    private String url;


    /**
     * 前端组件路径
     */
    @NotBlank(message = "前端组件路径不能为空")
    private String component;

    /**
     * 菜单显示顺序
     */
    @NotNull(message = "菜单显示顺序不能为空")
    @Min(value = 1, message = "顺序最小为1")
    private Integer sort;

    /**
     * 菜单icon
     */
    @NotBlank(message = " 菜单icon不能为空")
    private String icon;

    /**
     * 前端是否隐藏，true-隐藏 false-显示
     */
    @NotNull(message = "前端是否隐藏不能为空")
    private Boolean hidden;

    /**
     * 是否layout内容
     */
    @NotNull(message = "是否layout内容")
    private Boolean layoutContent;

    /**
     * 菜单状态，true-启用 false-停用
     */
    @NotNull(message = "菜单状态不能为空")
    private Boolean status;

    /**
     * 外链状态，true-是 false-不是
     */
    @NotNull(message = "外链状态不能为空")
    private Boolean external;

    /**
     * 是否与卫星关联
     */
    @NotNull(message = "卫星关联状态不能为空")
    private Boolean satelliteRelated;

}
