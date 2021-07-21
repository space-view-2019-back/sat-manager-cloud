 package com.ht.cloud.vo.hy;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
 public class RespEmergencyApplyVo {
    /**
     * 申请ID
     */
    private String token;

    /**
     * 卫星两行根数代号
     */
    private String satelliteCatlogNum;
    
    /**
     * 状态
     */
    private  Boolean status;
    
    
    /**
     * 卫星两行根数代号
     */
    private String description;
    
    /**
     * 测控
     */
    private RespEmergencyApplyPlanVo plans;
}
