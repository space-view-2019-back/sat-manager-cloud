package com.ht.cloud.vo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-05-10
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BInstructionTemplateVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 模板名称
     */
    private String name;

    /**
     * 模板描述
     */
    private String description;

    /**
     * 创建人ID，对应s_user表ID
     */
    private Long createUserId;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新人id
     */
    private Long updateUserId;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 卫星ID，对应b_satellite表ID
     */
    private Long satelliteId;

    /**
     * 模板类型，1-数传 2-成像
     */
    private Integer type;
    /**
     * 创建者名字
     */
    private String createrName;
    /**
     * 更新者名字
     */
    private String updaterName;
    /**
     * 卫星名
     */
    private String satelliteCNName;



}
