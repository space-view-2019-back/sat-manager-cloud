package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-06-10
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RUserParamPermission implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 用户id，对应s_user表
     */
    private Long userId;

    /**
     * 参数id，对应b_param表
     */
    private Long paramId;

    /**
     * 卫星id，对应b_satellite表
     */
    private Long satelliteId;
}
