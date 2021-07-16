package com.ht.cloud.entity;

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
 * @since 2021-07-16
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BDataTransmissionErrorFrameLog implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 虚拟信道标识
     */
    private String virtualChannelCode;

    /**
     * 问题帧类型 1-帧缺失 2-帧错误
     */
    private Integer errorType;

    /**
     * 问题帧前一有效帧序号
     */
    private Integer preFrameCount;

    /**
     * 问题帧后一有效帧序号
     */
    private Integer nextFrameCount;

    /**
     * 问题帧前一有效帧地址
     */
    private String preFrameAddress;

    /**
     * 问题帧后一有效帧地址
     */
    private String nextFrameAddress;

    /**
     * 数据插入时间
     */
    private LocalDateTime insertTime;

    /**
     * 是否重传标识，true-已重传 false-未重传
     */
    private Boolean retransmitFlag;

    /**
     * 数据重传时间
     */
    private LocalDateTime retransmitTime;


}
