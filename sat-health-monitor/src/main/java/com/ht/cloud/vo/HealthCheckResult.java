package com.ht.cloud.vo;

import java.util.ArrayList;
import java.util.List;

import com.ht.cloud.entity.BParamData;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class HealthCheckResult {

    private BParamData paramData;
    
    private List<HealthCheckDetail> checkDtlList;

    public HealthCheckResult( BParamData paramData) {
       this.paramData = paramData;
       this.checkDtlList = new ArrayList<>();
    }
    
    public void addCheckDetail(HealthCheckDetail reuslt) {
        if(null != reuslt) {
            this.checkDtlList.add(reuslt);
        }
    }
}
