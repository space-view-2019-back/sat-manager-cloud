package com.ht.cloud.model.bo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FixChannelConfig {

    /**
     * 时间类型
     */
    private String timeType;

    /**
     * 时间周开始下标
     */
    private Integer timeWeekStart;

    /**
     * 时间周结束下标
     */
    private Integer timeWeekEnd;

    /**
     * 时间秒开始下标
     */
    private Integer timeSecondStart;

    /**
     * 时间秒结束下标
     */
    private Integer timeSecondEnd;

    /**
     * 正则表达式
     */
    private String regexp;

    /**
     * 正则表达式
     */
    private String header;

    /**
     * 数据大小（byte）
     */
    private Integer headerSize;

    /**
     * 最大处理数
     */
    private Integer batchSize;

    private String subChannel;

}