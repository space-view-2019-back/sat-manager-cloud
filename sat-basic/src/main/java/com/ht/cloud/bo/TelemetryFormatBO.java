package com.ht.cloud.bo;

import cn.hutool.json.JSONObject;
import lombok.Data;

import java.util.List;

/**
 * <p>
 *
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-17
 */
@Data
public class TelemetryFormatBO {


    /**
     * 遥测帧对应解析配置（json方式存储）
     */
    private String frameConfig;

    /**
     * 遥测包对应解析配置（json方式存储）
     */
    private String packageConfig;

    /**
     * 遥测帧对应的类别（通过帧类型名找到对应的处理类）
     */
    private String frameType;

    /**
     * 对应的b_satellite表id
     */
    private Long satelliteId;
    /**
     * 开始数位
     */
    private Long offset;
    /**
     * 长度
     */
    private Long length;
    /**
     * 固定值
     */
    private String fixedValue;

    /**
     * Bo
     */
    private List<RegexBO> packgeFormatBOs;

    private List<RegexBO> frameRegexBOS;

    private JSONObject frameConfig1;
    private JSONObject packageConfig1;

}
