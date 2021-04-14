package com.ht.cloud.entity;

import java.io.Serializable;
import java.util.List;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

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
public class SRole implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 角色名称
     */
    private String roleName;

    /**
     * 角色描述
     */
    private String roleDesc;

    /*========================以下为自定义参数========================*/
    /**
     * 角色对应的用户
     */
    @TableField(exist = false)
    private List<SUser> userList;

    /**
     * 角色对应的权限
     */
    @TableField(exist = false)
    private List<SPermission> permissionList;

    /**
     * 角色对应的参数权限
     */
    @TableField(exist = false)
    private List<BParam> paramList;


}
