package com.ht.cloud.vo;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ht.cloud.entity.BTle;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class QueryBtleConditionVO {

    /**
     * 卫星ID
     */
    private Long satelliteId;
    /**
     * 卫星名
     */
    private String satName;
    /**
     * 星历开始时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime tleTimeStart;
    /**
     * 星历结束时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime tleTimeEnd;
    /**
     * 两行数入库开始时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime insertTimeStart;
    /**
     * 两行数入库结束时间
     */
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime insertTimeEnd;
    /**
     * 分页参数
     */
    private Page<BTle> tlePage;
}
