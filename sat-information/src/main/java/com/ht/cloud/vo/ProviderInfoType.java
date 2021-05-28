 package com.ht.cloud.vo;

import java.util.List;

import com.ht.cloud.entity.BProviderFrameConfig;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
 public class ProviderInfoType {
    
    /**
     * 信息类型
     */
    private String type;
    
    /**
     * 配置详情
     */
    private List<BProviderFrameConfig> handle;    

}
