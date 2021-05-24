package com.ht.cloud.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 *
 * </p>
 *
 * @author ljh
 * @since 2021-05-24
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SServiceLogBO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    @TableId(type = IdType.ASSIGN_UUID)
    private Long id;

    /**
     * 微服务名称
     */
    private String service;

    /**
     * 日志类型
     */
    private Integer type;

    /**
     * 日志类型描述
     */
    private String typeDescription;

    /**
     * 日志类型关联ID
     */
    private Long typeInfo;

    /**
     * 日志内容
     */
    private String content;

    /**
     * 插入时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime insertTime;

    /**
     * 卫星ID
     */
    private Long satelliteId;

    /**
     * 卫星名
     */
    private String satelliteName;

    /**
     * s_user表ID
     */
    private Long operateUserId;

    /**
     * 操作人名字
     */
    private String userName;


}
