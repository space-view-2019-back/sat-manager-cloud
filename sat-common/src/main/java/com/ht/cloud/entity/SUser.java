package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.enums.GenderEnum;
import com.ht.cloud.enums.UserStatusEnum;
import com.ht.cloud.vo.RouterVO;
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
 * @since 2022-06-09
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 用户账号
     */
    private String username;

    /**
     * 用户名称
     */
    private String nickname;

    /**
     * 用户密码
     */
    private String password;

    /**
     * 用户头像地址，支持OBS/URL
     */
    private String avatar;

    /**
     * 性别 0-未知 1-男 2-女
     */
    private GenderEnum gender = GenderEnum.UNKNOWN;

    /**
     * 来源，公司内部/23所/寰宇/空间中心等
     */
    private String source;

    /**
     * 手机号
     */
    private String mobile;

    /**
     * 公司座机号
     */
    private String telephone;

    /**
     * 用户邮箱
     */
    private String email;

    /**
     * 部门
     */
    private String department;

    /**
     * 职位
     */
    private String position;

    /**
     * 创建时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /**
     * 最近一次登录时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime lastLoginTime;

    /**
     * 用户状态，0-禁用 1-正常 2-审核中 3-风险
     */
    private UserStatusEnum status;

    /*====================================自定义参数==================================*/

    @TableField(exist = false)
    private String roleNames;

    /**
     * 值班日期
     */
    @TableField(exist = false)
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd", timezone = "GMT+8")
    private LocalDateTime caretakerTime;

    /**
     * 用户卫星id
     */
    @TableField(exist = false)
    private String satellites;

    /**
     * 用户参数
     */
    @TableField(exist = false)
    private List<BParam> params;

    /**
     * 用户角色id
     */
    @TableField(exist = false)
    private Set<Long> roleIds;

    /**
     * 用户菜单
     */
    @TableField(exist = false)
    private List<SMenu> menus;

    /**
     * 用户菜单
     */
    @TableField(exist = false)
    private List<SMenu> menuTrees;

    /**
     * 用户资源
     */
    @TableField(exist = false)
    private List<SMenuResource> menuResources;

    /**
     * 用户路由
     */
    @TableField(exist = false)
    private List<RouterVO> routers;

    /**
     * 在线状态
     */
    @TableField(exist = false)
    private boolean onLine = false;

}
