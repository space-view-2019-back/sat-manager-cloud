package com.ht.cloud.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author wh
 * @since 2022-05-26
 */
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class RRole implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 角色模板id，对应s_role_template
     */
    private Long templateId;

    /**
     * 卫星id，对应b_satellite
     */
    private Long satelliteId;


    @TableField(exist = false)
    private String roleName;


    public RRole(Long templateId, Long satelliteId) {
        super();
        this.templateId = templateId;
        this.satelliteId = satelliteId;
    }

}
