 package com.ht.cloud.vo.hy;

import java.util.List;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
 public class ReqEmergencyApplyHeaderVo {
    
    
    /**
     * 申请集合
     */
    private List<ReqEmergencyApplyVo> applications;
}
