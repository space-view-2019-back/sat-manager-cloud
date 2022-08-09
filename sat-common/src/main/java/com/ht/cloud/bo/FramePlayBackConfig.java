package com.ht.cloud.bo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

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
     * 测控圈次id
     */
    private Long telemetryPlanId;

    /**
     * 数据插入时间
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss:SSS")
    private LocalDateTime insertTime;

    /**
     * 帧回放间隔
     */
    private Integer interval = 0;

    /**
     * 是否星时校准
     */
    Boolean needCorrectTime;

    /**
     * 是否异常判读
     */
    Boolean needHealthCheck;

    /**
     * 是否通过WebSocket推送
     */
    Boolean needPushByWebSocket;

    /**
     * 是否跳过延遥解析（can数据跳过延遥包解析）
     */
    Boolean skipDelayedPackage = false;
    
    /**
     * 是否删除源文件
     */
    Boolean removeSourceFile = false;
}
