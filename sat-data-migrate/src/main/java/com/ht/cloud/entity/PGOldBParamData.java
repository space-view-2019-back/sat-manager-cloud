package com.ht.cloud.entity;

import com.baomidou.mybatisplus.annotation.TableName;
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
 * @since 2022-01-25
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("b_param_data")
public class PGOldBParamData implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键-int8雪花算法
     */
    private Long id;

    /**
     * 源码值
     */
    private String rawValue;

    /**
     * 工程值
     */
    private String paraValue;

    /**
     * 工程值（描述类型-带详情 非描述类型-带符号）
     */
    private String paraValueDetail;

    /**
     * 实时/延时标志 0-实时 1-延时
     */
    private Integer delayFlag;

    /**
     * 异常标识 1-超出门限错误 2-状态类错误 3-随时间变化错误
     */
    private Integer errorFlag;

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
    private Integer satelliteId;

    /**
     * b_frame_data表id
     */
    private Long frameDataId;

    /**
     * b_param表id
     */
    private String paramId;
}
