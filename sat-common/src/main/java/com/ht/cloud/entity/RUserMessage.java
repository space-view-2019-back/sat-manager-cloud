package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * <p>
 *
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class RUserMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 消息类型
     * 1 - 正常信息
     * 2 - 警告信息
     * 3 - 错误信息
     */
    private Integer type;

    /**
     * 消息标题
     */
    private String title;

    /**
     * 消息体
     */
    private String message;
    /**
     * 消息标签
     */
    private String lable;

    @TableField(exist = false)
    private Long paramId;

    @TableField(exist = false)
    private BSatellite satellite;

    @TableField(exist = false)
    private BParamData paramData;

    public RUserMessage() {
    }

    public RUserMessage(Integer type, String title, String message, Long paramId, BSatellite satellite,String lable) {
        this.type = type;
        this.title = title;
        this.message = message;
        this.paramId = paramId;
        this.satellite = satellite;
        this.lable = lable;
    }
}
