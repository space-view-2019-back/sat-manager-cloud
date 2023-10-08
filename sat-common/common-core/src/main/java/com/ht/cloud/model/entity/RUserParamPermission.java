package com.ht.cloud.model.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-08-31
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RUserParamPermission implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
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
