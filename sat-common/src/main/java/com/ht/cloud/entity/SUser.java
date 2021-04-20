package com.ht.cloud.entity;

import java.io.Serializable;
import java.util.List;
import java.util.Set;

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
public class SUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 用户账号
     */
    private String userCode;

    /**
     * 用户姓名
     */
    private String nickname;

    /**
     * 用户密码
     */
    private String password;

    /**
     * 盐值
     */
    private String salt;

    /**
     * 用户手机号
     */
    private String mobile;

    /**
     * 用户头像URL
     */
    private String avatar;

    /**
     * 用户状态 true-启用 false-停用
     */
    private Boolean status;

    /**
     * 用户邮箱
     */
    private String eamil;

    /*====================================自定义参数==================================*/
    /**
     * 用户拥有的角色id
     */
    @TableField(exist = false)
    private List<Long> roleIdList;

    /**
     * 用户拥有的角色
     */
    @TableField(exist = false)
    private List<SRole> roleList;

    /**
     * 用户拥有的菜单
     */
    @TableField(exist = false)
    private Set<Long> menuIdSet;

    /**
     * 用户拥有的权限编码
     */
    @TableField(exist = false)
    private Set<String> permissionCodeSet;

    /**
     * 用户拥有参数权限的参数ID
     */
    @TableField(exist = false)
    private Set<Long> paramIdSet;



}
