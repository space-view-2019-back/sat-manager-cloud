package com.ht.cloud.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-30
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RUserApplication implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 卫星id
     */
    private Long satelliteId;

    /**
     * 角色id
     */
    private String roleIds;

    /**
     * 权限id
     */
    private String permissionIds;

    /**
     * 申请人id
     */
    private Long userId;

    /**
     * 申请说明
     */
    private String applicationDesc;

    /**
     * 申请日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime insertTime;

    /**
     * 审核状态  1- 待审核  2-申请被通过   3-申请被拒绝
     */
    private Integer status;

    /**
     * 审核日期
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime examineTime;

    /**
     * 审核说明
     */
    private String examineDesc;
    /**
     * 审核人id
     */
    private Long examineUserId;
}
