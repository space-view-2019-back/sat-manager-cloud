package com.ht.cloud.bo;

import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.Data;

/**
 * @program: sat-manager-cloud
 * @description: 遥测帧回放配置
 * @author: JiachengLai
 * @create: 2022-04-13
 **/
@Data
public class FramePlayBackConfig {

    /**
     * 卫星id
     */
    private Long satelliteId;

    /**
     * OBS桶名称（用于OBS回放）
     */
    private String bucketName;

    /**
     * OBS文件路径（用于OBS回放）
     */
    private String obsFilePath;

    /**
     * 文件路径（用于文件回放）
     */
    private String filePath;

    /**
     * 解析内容（用于数据回放）
     */
    private String hexData;

    /**
     * 帧回放间隔
     */
    private Integer interval = 0;

    /**
     * 遥测帧解析配置
     */
    private TelemetryParseConfig parseConfig;

    /**
     * 是否删除源文件
     */
    Boolean removeSourceFile = false;

    boolean canData = false;
}
