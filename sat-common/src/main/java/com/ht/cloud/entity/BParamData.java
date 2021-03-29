package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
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
 * @since 2020-06-18
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class BParamData implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 源码值
     */
    private String rawValue;

    /**
     * 工程值
     */
    private Double paramValue;

    /**
     * 工程值（描述类型-带详情 非描述类型-带符号）
     */
    private String paramValueDetail;

    /**
     * 实时/延时标志 false-实时 true-延时
     */
    private Boolean delayFlag;

    /**
     * 异常标识 1-超出门限错误 2-状态类错误 3-随时间变化错误
     */
    private Short errorFlag;

    /**
     * 星上时间
     */
    private LocalDateTime satelliteTime;

    /**
     * 入库时间
     */
    private LocalDateTime insertTime;

    /**
     * b_satellite表id
     */
    private Long satelliteId;

    /**
     * b_frame_data表id
     */
    private Long frameDataId;

    /**
     * b_param表id
     */
    private Long paramId;

    /*========================以下为自定义参数========================*/
    /**
     * paramId对应的param entity
     */
    @TableField(exist = false)
    private BParam param;
}
