package com.ht.cloud.vo.hy;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.ht.cloud.entity.BWorkPlans;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
 public class ResultWorkPlanVo {

    /**
     * 计划个数
     */
    private Integer number;
    
    /**
     * 计划列表
     */
    @JsonProperty("taskdata")
    private List<BWorkPlans> taskData;
}
