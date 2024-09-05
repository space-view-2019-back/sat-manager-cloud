package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.ht.cloud.utils.StrUtil;
import lombok.*;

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
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class SMenuResource implements Serializable {

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 菜单id，对应s_menu表
     */
    private Long menuId;

    /**
     * 资源名称
     */
    private String name;

    /**
     * 资源代号
     */
    private String code;

    /**
     * 资源对应的后端接口，可填写多个接口，接口间以,分割
     */
    private String interfaceUrl;

    /**
     * 资源显示顺序
     */
    private Integer sort;


    /**
     *
     */
    private boolean require;

    @TableField(exist = false)
    private Long satelliteId;

    /**
     * 资源代号
     */
    private String resourceCode;

    public String permissionKey() {
        return StrUtil.permissionKey(interfaceUrl, satelliteId);
    }
}
