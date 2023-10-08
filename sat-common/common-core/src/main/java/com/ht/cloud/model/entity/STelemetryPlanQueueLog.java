package com.ht.cloud.model.entity;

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
 * @author wh
 * @since 2021-06-02
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class STelemetryPlanQueueLog implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 雪花ID
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 圈次ID
     */
    private Long telemetryPlanId;

    /**
     * 队列历史日志
     */
    private String queueLog;

    /**
     * 插入时间
     */
    private LocalDateTime insertTime;


}
