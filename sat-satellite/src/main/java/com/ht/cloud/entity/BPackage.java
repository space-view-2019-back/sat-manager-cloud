package com.ht.cloud.entity;

import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-02
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BPackage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-UUID
     */
    private String id;

    /**
     * 星上包代号
     */
    private String pkgFlag;

    /**
     * 包长
     */
    private Integer pkgLen;

    /**
     * 包描述
     */
    private String pkgDesc;

    /**
     * 更新周期(毫秒)
     */
    private Integer updateTime;

    /**
     * 程序所用包代号
     */
    private String pkgCode;

    /**
     * b_satellite表id
     */
    private Long satelliteId;


}
