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
public class MenuResourceDTO {


    /**
     * 主键-雪花算法
     */
    private Long id;

    /**
     * 菜单id，对应s_menu表
     */
    @NotNull(message = "菜单id不能为空")
    private Long menuId;

    /**
     * 资源名称
     */
    @NotBlank(message = "资源名称不能为空")
    private String name;

    /**
     * 资源代号
     */
    @NotBlank(message = "资源代号不能为空")
    private String code;

    /**
     * 资源对应的后端接口，可填写多个接口，接口间以,分割
     */
    @NotBlank(message = "资源接口不能为空")
    private String interfaceUrl;

    /**
     * 资源显示顺序
     */
    @NotNull(message = "菜单显示顺序不能为空")
    @Min(value = 1, message = "顺序最小为1")
    private Integer sort;

    private boolean require = false;

}
