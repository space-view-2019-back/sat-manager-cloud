package com.ht.cloud.dataHandler;

import cn.hutool.core.collection.CollectionUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BDataTransmissionFrameConfig;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.enums.DataTransmissionConfigTypeEnum;
import com.ht.cloud.enums.HandleTypeEnum;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
    protected Map<DataTransmissionConfigTypeEnum, List<BDataTransmissionFrameConfig>> handleTypeFrameConfigsMap;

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
        Object frameConfigsJson = ServiceUtil.serviceUtil.redisService
                .hGet(RedisGlobalConstant.HASH_SMC_DATATRANSMISSION_BDATATRANSMISSIONFRAMECONFIG, String.valueOf(satelliteId));
        this.frameConfigs = JacksonUtil.parseObject(frameConfigsJson.toString(), new TypeReference<List<BDataTransmissionFrameConfig>>() {
        });

        /* 配置类分组 */
        this.handleTypeFrameConfigsMap = this.frameConfigs.stream().filter(e -> e.getHandleType() != null)
                .collect(Collectors.groupingBy(BDataTransmissionFrameConfig::getHandleType));

        /* 加载各类型配置 */
        this.fixedValueConfigs = this.handleTypeFrameConfigsMap.get(DataTransmissionConfigTypeEnum.FIXED_VALUE);
        this.virtualChannelConfig = this.handleTypeFrameConfigsMap.get(DataTransmissionConfigTypeEnum.CHANNEL).get(0);
        this.virtualChannelFrameCountConfig = this.handleTypeFrameConfigsMap.get(DataTransmissionConfigTypeEnum.CHANNEL_COUNT).get(0);
        this.frameLengthConfig = this.handleTypeFrameConfigsMap.get(DataTransmissionConfigTypeEnum.FRAME_LENGTH).get(0);
        this.effectiveDataConfig = this.handleTypeFrameConfigsMap.get(DataTransmissionConfigTypeEnum.CHANNEL_DATA).get(0);
        this.playbackFlagConfig = this.handleTypeFrameConfigsMap.get(DataTransmissionConfigTypeEnum.RETRANSMIT_FLAG).get(0);

        List<BDataTransmissionFrameConfig> playbackAddressConfigs = this.handleTypeFrameConfigsMap.get(DataTransmissionConfigTypeEnum.ADDRESS);
        this.playbackAddressConfig = CollectionUtil.isEmpty(playbackAddressConfigs) ? null : playbackAddressConfigs.get(0);

        List<BDataTransmissionFrameConfig> validateConfigs = this.handleTypeFrameConfigsMap.get(DataTransmissionConfigTypeEnum.ERROR_CONTROL_CODE);
        this.validateConfig = CollectionUtil.isEmpty(validateConfigs) ? null : validateConfigs.get(0);
    }
}
