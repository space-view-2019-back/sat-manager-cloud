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
 * @since 2022-09-16
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BCustomizedParam implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-雪花算法
     */
    private Long id;

    /**
     * 参数代号
     */
    private String paraCode;

    /**
     * 参数名称
     */
    private String paraName;

    /**
     * 解析类型，1-公式 2-函数
     */
    private Integer handleType;

    /**
     * 解析描述，具体内容取决于解析类型
     */
    private String handleDesc;

    /**
     * 参数单位
     */
    private String paraUnit;

    /**
     * 卫星id，对应b_satellite
     */
    private Long satelliteId;

    /**
     * 参数用户，对应s_user，有用户id则为用户私有的，无用户id则为公共的
     */
    private Long userId;

    /**
     * 自定义遥测包id，对应b_customized_package
     */
    private Long customizedPackageId;

    /**
     * 健康状态判读时是否与上一圈比较
     */
    private Boolean isCompareWithPrevious;


}
