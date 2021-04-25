package com.ht.cloud.entity;

import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * <p>
 * 
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-08
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class SCaretakerLog implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 创建时间
     */
    private LocalDateTime insertTime;

    /**
     * 创建人ID
     */
    private Long insertUserId;

    /**
     * 日志内容
     */
    private String content;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 日志类型
     */
    private String logType;

    /**
     * 值班计划ID
     */
    private Long caretakerPlanId;

    /**
     * 1 可修改，0 不可修改
     */
    private Integer flag;

}
