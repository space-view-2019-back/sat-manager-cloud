package com.ht.cloud.bo;

import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BStation;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PlanInfosBO {

    private static final long serialVersionUID = 1L;

    /**
     * 计划接收ID
     */
    private Long id;
    /**
     * 计划开始时间
     */
    private LocalDateTime scheduledStartTime;
    /**
     * 计划结束时间
     */
    private LocalDateTime scheduledEndTime;
    /**
     * 实际开始时间
     */
    private LocalDateTime actualStartTime;
    /**
     * 实际结束时间
     */
    private LocalDateTime actualEndTime;
    /**
     * 卫星对象
     */
    private BSatellite satellite;
    /**
     * 地面站对象
     */
    private BStation station;

}
