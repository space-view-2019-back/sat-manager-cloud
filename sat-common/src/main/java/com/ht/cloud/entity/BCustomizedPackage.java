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
 * @since 2022-06-22
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BCustomizedPackage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 自定义遥测包代号
     */
    private String pkgCode;

    /**
     * 自定义遥测包描述
     */
    private String pkgDesc;

    /**
     * 卫星id，对应b_satellite
     */
    private Long satelliteId;

    /**
     * 用户id，对应s_user,有用户id则为用户私有的，无用户id则为公共的
     */
    private Long userId;


}
