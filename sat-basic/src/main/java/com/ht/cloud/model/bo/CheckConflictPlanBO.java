package com.ht.cloud.model.bo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description: 需要冲突检测的任务
 * @author: JiachengLai
 * @create: 2022-03-09
 **/

@Data
public class CheckConflictPlanBO {

    /**
     * 前端传递过来的唯一任务id
     */
    private String key;

    /**
     * 类型类型
     * 1-测控
     * 2-数传
     * 3-成像
     */
    private Integer type;

    /**
     * 卫星id
     */
    private Long satelliteId;

    /**
     * 地面站id
     */
    private Long stationId;

    /**
     * 任务预计开始时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime startTime;

    /**
     * 任务预计结束时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

}
