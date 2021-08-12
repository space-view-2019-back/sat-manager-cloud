package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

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
    @JsonAlias("user_name")
    private String username;

    /**
     * 用户姓名
     */
    private String nickname;

    /**
     * 用户密码
     */
    private String password;

    /**
     * 用户手机号
     */
    private String mobile;

    /**
     * 用户头像URL
     */
    private String avatar;

    /**
     * 用户状态
     * 1 - 启用
     * 2 - 禁用
     */
    private Integer status;

    /**
     * 用户邮箱
     */
    private String email;

    /**
     * 创建时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /**
     * 最后登录时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime loginTime;

    /**
     * 用户座机
     */
    private String telephone;
    /**
     * 用户职位
     */
    private String position;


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
     * 用户拥有的参数id
     */
    @TableField(exist = false)
    private List<Long> paramIdList;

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

}
