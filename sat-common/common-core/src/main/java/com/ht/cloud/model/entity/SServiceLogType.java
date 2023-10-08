package com.ht.cloud.model.entity;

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
 * @author lijinghua
 * @since 2021-05-25
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SServiceLogType implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 微服务名称
     */
    private String serviceName;

    /**
     * 日志类型
     */
    private Integer type;

    /**
     * 日志描述
     */
    private String description;

    /**
     * 是否需要业务id
     */
    private Boolean isNeedBusinessId;

    /**
     * 是否需要卫星id
     */
    private Boolean isNeedSatelliteId;

    /**
     * 是否需要操作用户id
     */
    private Boolean isNeedOperatorId;

    /**
     * 业务id描述
     */
    private String businessIdDescription;

    /**
     * 业务tableName
     */
    private String businessTableName;


}
