 package com.ht.cloud.vo.hy;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
 public class RespEmergencyApplyPlanVo {
    
    /**
     * 测控
     */
    private RespEmergencyApplyDetailVo ttc;
    
    /**
     * 数传
     */
    private RespEmergencyApplyDetailVo hdt;
}
