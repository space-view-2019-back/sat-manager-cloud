package com.ht.cloud.bo.frame;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BDataTransmissionFrameConfig;
import com.ht.cloud.enums.HandleTypeEnum;
import com.ht.cloud.util.ServiceUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 数传帧基础类
 * @author: JiachengLai
 * @create: 2021-04-02
 **/

@Slf4j
@Getter
@Setter
public abstract class BaseDataTransmission {

    private Long satelliteId; // 卫星id
    private List<BDataTransmissionFrameConfig> FrameConfigList; // 数传帧格式
    private Map<Integer, List<BDataTransmissionFrameConfig>> handleTypeBDataTransmissionFormatsMap; // key-handleType value-bDataTransmissionFormats的Map

    /* 数传解析基本配置 */
    BDataTransmissionFrameConfig frameLengthConfig;             // 遥测帧长度配置
    List<BDataTransmissionFrameConfig> fixedValueConfigs;       // 固定值配置
    BDataTransmissionFrameConfig dataTypeConfig;                // 虚拟信道标识符配置
    BDataTransmissionFrameConfig continueConfig;                // 连续性标识配置
    List<BDataTransmissionFrameConfig> playBackAddrConfigs;     // 回放地址配置
    BDataTransmissionFrameConfig dataConfig;                    // 数据域配置

    public BaseDataTransmission(Long satelliteId) {
        this.satelliteId = satelliteId;
    }

    /**
     * 加载数传文件
     */
    public abstract void loadFile(String filePath);

    /**
     * 创建数传产出文件输出目录
     */
    public abstract void createOutputFolders(String outputFilePath);

    /**
     * 获取遥测数据解析规则
     */
    public void loadDataTransmissionConfig() {
        Object FrameConfigListObject = ServiceUtil.serviceUtil.redisService
                .hGet(RedisGlobalConstant.HASH_SMC_DATATRANSMISSION_BDATATRANSMISSIONFRAMECONFIG, String.valueOf(satelliteId));
        this.FrameConfigList = JacksonUtil.parseObject(FrameConfigListObject.toString(), new TypeReference<List<BDataTransmissionFrameConfig>>() {
        });
        this.handleTypeBDataTransmissionFormatsMap = this.FrameConfigList.stream()
                .filter(e -> e.getHandleType() != null)
                .collect(Collectors.groupingBy(BDataTransmissionFrameConfig::getHandleType));

        /* 加载各类型配置 */
        this.fixedValueConfigs = this.handleTypeBDataTransmissionFormatsMap.get(HandleTypeEnum.FIXED_VALUE.getType());
        this.dataTypeConfig = this.handleTypeBDataTransmissionFormatsMap.get(HandleTypeEnum.DATA_TYPE.getType()).get(0);
        this.continueConfig = this.handleTypeBDataTransmissionFormatsMap.get(HandleTypeEnum.CONTINUE_FLAG.getType()).get(0);
        this.frameLengthConfig = this.handleTypeBDataTransmissionFormatsMap.get(HandleTypeEnum.FRAME_LENGTH.getType()).get(0);
        this.dataConfig = this.handleTypeBDataTransmissionFormatsMap.get(HandleTypeEnum.DATA.getType()).get(0);
        this.playBackAddrConfigs = this.handleTypeBDataTransmissionFormatsMap.get(HandleTypeEnum.PLAYBACK_ADDRESS.getType());
    }

    /**
     * 数传解包
     */
    public abstract void unpack();

    /**
     * 校验固定位
     */
    public abstract Boolean checkFixedValue(byte[] bytes);

    /**
     * 加载数传文件
     */
    public abstract void loadFileAndStream() throws Exception;

    /**
     * 计算checkSum确认数据完整性正确性
     */
    public abstract void calcCheckSum();

    /**
     * 判断遥测帧连续性
     */
    public abstract boolean isContinuous(DataTransmissionFrame currentFrame, long maxFrameCount);

    /**
     * 读取文件
     */
    public abstract void readFile() throws Exception;

    /**
     * 数传帧分类
     */
    public abstract void classifyFrame(String dataType, byte[] bytes);
}
