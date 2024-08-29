package com.ht.cloud.model.vo.log;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PlanErrorLogVo {

    private String type;
    private String description;

}
