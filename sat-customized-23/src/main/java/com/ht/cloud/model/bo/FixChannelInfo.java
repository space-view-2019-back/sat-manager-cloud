package com.ht.cloud.model.bo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FixChannelInfo {


    /**
     * 子包配置
     */
    private Map<String,FixChannelConfig> fixConfig;

}