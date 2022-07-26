package com.ht.cloud.entity;

import java.io.Serializable;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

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
public class RRoleParam implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 角色id，对应r_role表
     */
    private Long roleId;

    /**
     * 卫星id，对应b_satellite表
     */
    private Long satelliteId;

    /**
     * 参数id，对应b_param表
     */
    private Long paramId;

    /**
     * 是否为自定义参数
     */
    private boolean customized;

    public RRoleParam(Long roleId, Long satelliteId, Long paramId) {
        super();
        this.roleId = roleId;
        this.satelliteId = satelliteId;
        this.paramId = paramId;
    }

    public RRoleParam(Long roleId, Long satelliteId) {
        super();
        this.roleId = roleId;
        this.satelliteId = satelliteId;
    }
    
}
