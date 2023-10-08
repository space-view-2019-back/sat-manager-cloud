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
public class FixChannelData {


    /**
     * 过境总数
     */
    private Long satelliteId;


    /**
     * 时间间隔（c超过这个时间段，会丢弃数据）
     */
    private Long timeInterval;

    /**
     * 渠道配置
     */
    private Map<String,FixChannelInfo> fixChannel;

}