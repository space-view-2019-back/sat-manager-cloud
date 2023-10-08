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
public class MenuCatalogueDTO {

    private Long id;

    /**
     * 父级ID
     */
    private Long parentId;

    /**
     * 菜单名称
     */
    @NotBlank(message = "目录名称不能为空")
    private String name;


    /**
     * 菜单显示顺序
     */
    @NotNull(message = "目录顺序不能为空")
    @Min(value = 1, message = "顺序最小为1")
    private Integer sort;

    /**
     * 菜单icon
     */
    @NotBlank(message = "目录icon不能为空")
    private String icon;

    /**
     * 菜单状态，true-启用 false-停用
     */
    @NotNull(message = "目录状态不能为空")
    private Boolean status;

}
