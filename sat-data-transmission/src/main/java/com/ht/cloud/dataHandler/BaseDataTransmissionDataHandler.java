package com.ht.cloud.dataHandler;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BDataTransmissionFrameConfig;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.enums.HandleTypeEnum;
import com.ht.cloud.util.ServiceUtil;
import com.ht.cloud.utils.JacksonUtil;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat-manager-cloud
 * @description: 数传数据解析基类
 * @author: JiachengLai
 * @create: 2021-07-19
 **/

@Slf4j
@Getter
@Setter
public class BaseDataTransmissionDataHandler {

    /**
     * 卫星id
     */
    protected Long satelliteId;

    /**
     * 数传任务id
     */
    protected Long dataTransmissionTaskId;

    /**
     * 数传任务对象
     */
    protected BDataTransmissionTask dataTransmissionTask;

    /**
     * 数传数据解析配置
     */
    protected List<BDataTransmissionFrameConfig> frameConfigs;

    /**
     * handleTypeFrameConfigsMap
     * key-handleType value-frameConfigsMap
     */
    protected Map<Integer, List<BDataTransmissionFrameConfig>> handleTypeFrameConfigsMap;

    /**
     * 数传解析基本配置-数传帧长度配置
     */
    protected BDataTransmissionFrameConfig frameLengthConfig;

    /**
     * 数传解析基本配置-数传帧中固定值配置
     */
    protected List<BDataTransmissionFrameConfig> fixedValueConfigs;

    /**
     * 数传解析基本配置-虚拟信道标识符配置
     */
    protected BDataTransmissionFrameConfig virtualChannelConfig;

    /**
     * 数传解析基本配置-连续性标识配置
     */
    protected BDataTransmissionFrameConfig virtualChannelFrameCountConfig;

    /**
     * 数传解析基本配置-回放地址配置
     */
    protected BDataTransmissionFrameConfig playbackAddressConfig;

    /**
     * 数传解析基本配置-帧校验配置
     */
    protected BDataTransmissionFrameConfig validateConfig;

    /**
     * 数传解析基本配置-有效数据配置
     */
    protected BDataTransmissionFrameConfig effectiveDataConfig;

    /**
     * 数传解析基本配置-回放标识
     */
    protected BDataTransmissionFrameConfig playbackFlagConfig;

    /**
     * 数传解析基本配置-解析配置
     */
    protected BDataTransmissionFrameConfig analysisConfig;

    public BaseDataTransmissionDataHandler(Long satelliteId, Long dataTransmissionTaskId) {
        this.satelliteId = satelliteId;
        this.dataTransmissionTaskId = dataTransmissionTaskId;
        this.dataTransmissionTask = ServiceUtil.serviceUtil.dataTransmissionTaskService.getById(dataTransmissionTaskId);
        this.loadDataTransmissionFrameConfigs();
    }

    /**
     * 获取数传数据解析规则
     */
    private void loadDataTransmissionFrameConfigs() {
        /* 从缓存中获取对应卫星的所有数传帧配置 */
        Object frameConfigsJson = ServiceUtil.serviceUtil.redisService.hGet(RedisGlobalConstant.HASH_SMC_DATATRANSMISSION_BDATATRANSMISSIONFRAMECONFIG, String.valueOf(satelliteId));
        this.frameConfigs = JacksonUtil.parseObject(frameConfigsJson.toString(), new TypeReference<List<BDataTransmissionFrameConfig>>() {
        });

        /* 配置类分组 */
        this.handleTypeFrameConfigsMap = this.frameConfigs
                .stream()
                .filter(e -> e.getHandleType() != null)
                .collect(Collectors.groupingBy(BDataTransmissionFrameConfig::getHandleType));

        /* 加载各类型配置 */
        this.fixedValueConfigs = getConfigList(HandleTypeEnum.FIXED_VALUE);
        this.virtualChannelConfig = getConfig(HandleTypeEnum.VIRTUAL_CHANNEL);
        this.virtualChannelFrameCountConfig = getConfig(HandleTypeEnum.VIRTUAL_CHANNEL_FRAME_COUNT);
        this.frameLengthConfig = getConfig(HandleTypeEnum.FRAME_LENGTH);
        this.effectiveDataConfig = getConfig(HandleTypeEnum.EFFECTIVE_DATA);
        this.playbackFlagConfig = getConfig(HandleTypeEnum.PLAYBACK_FLAG);
        this.playbackAddressConfig = getConfig(HandleTypeEnum.PLAYBACK_ADDRESS);
        this.validateConfig = getConfig(HandleTypeEnum.ERROR_CONTROL_CODE);
        this.analysisConfig = getConfig(HandleTypeEnum.ANALYSIS_CONFIG);
    }

    /**
     * 获取数传配置
     */
    private List<BDataTransmissionFrameConfig> getConfigList(HandleTypeEnum handleTypeEnum) {
        return this.handleTypeFrameConfigsMap.get(handleTypeEnum.getType());
    }

    /**
     * 获取数传配置
     */
    private BDataTransmissionFrameConfig getConfig(HandleTypeEnum handleTypeEnum) {
        List<BDataTransmissionFrameConfig> configs = this.handleTypeFrameConfigsMap.get(handleTypeEnum.getType());
        if (CollectionUtil.isEmpty(configs)) {
            return null;
        }
        return configs.get(0);
    }

    /**
     * 是否需要提取Can中遥测帧
     */
    public Boolean needAnalysisCanTelemetryFrame() {
        if (ObjectUtil.isNull(this.analysisConfig)) {
            return false;
        }
        String configJson = this.analysisConfig.getHandleDetail();
        Map<String, Object> map = JacksonUtil.parseObject(configJson, Map.class);
        Object analysisCanTelemetryFrame = map.get("analysisCanTelemetryFrame");
        if (ObjectUtil.isNull(analysisCanTelemetryFrame)) {
            return false;
        }
        return Boolean.parseBoolean(analysisCanTelemetryFrame.toString());
    }
}
