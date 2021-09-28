 package com.ht.cloud.vo.hy;

import java.util.ArrayList;
import java.util.List;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
 public class ReqInsApplyHeaderVo {
    
    
    /**
     * 申请集合
     */
    private List<ReqInsApplyVo> applications = new ArrayList<>();
}
