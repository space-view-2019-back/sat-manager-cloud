 package com.ht.cloud.vo.hy;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
 public class ReqEmergencyApplyVo {
    
    /**
     * 申请ID
     */
    private String token;

    /**
     * 卫星两行根数代号
     */
    private String satelliteCatlogNum;
    
    /**
     * 测控
     */
    private ReqEmergencyApplyDetailVo ttc;
    
    /**
     * 数传
     */
    private ReqEmergencyApplyDetailVo hdt;
}
