package com.ht.cloud.factory.provider;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderFrameConfig;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.enums.HandleTypeEnum;
import com.ht.cloud.vo.enums.InformationTypeEnum;

import lombok.Getter;

@Getter
public abstract class BaseProvider {

    protected BProvider provider;

    protected String hexData;

    protected String telemetryData;

    protected Boolean isSuccessAck = false;

    protected String LOG_FORMFAT = " %s = %s[%s] || ";

    protected BSatellite satellite;

    /* 供应商数据解析基本配置 */
    protected BProviderFrameConfig satelliteConfig; // 卫星标识配置
    protected BProviderFrameConfig infoTypeConfig; // 信息类别配置
    protected BProviderFrameConfig sendSrcConfig; // 发送方标识
    protected BProviderFrameConfig sendTarConfig; // 接收方标识
    protected BProviderFrameConfig packageSeqConfig; // 包序号配置
    protected BProviderFrameConfig dateConfig; // 日期配置
    protected BProviderFrameConfig timeConfig; // 时间配置
    protected BProviderFrameConfig dataLenthConfig; // 数据域长度配置

    public void loadProviderConfig(BProvider provider) {

        this.provider = provider;
        isSuccessAck = false;
        Map<Integer, List<BProviderFrameConfig>> handleTypeProviderFrameConfigMap =
            ServiceUtil.util.providerFrameConfigService.getConfig(provider).stream()
                .sorted(Comparator.comparing(BProviderFrameConfig::getSort)).filter(e -> e.getHandleType() != null)
                .collect(Collectors.groupingBy(BProviderFrameConfig::getHandleType));
        satelliteConfig = handleTypeProviderFrameConfigMap.get(HandleTypeEnum.SATELLITE_MARK.getType()).get(0);
        infoTypeConfig = handleTypeProviderFrameConfigMap.get(HandleTypeEnum.INFORMATION_TYPE.getType()).get(0);
        dataLenthConfig = handleTypeProviderFrameConfigMap.get(HandleTypeEnum.DATA_LENGTH.getType()).get(0);
        sendSrcConfig = handleTypeProviderFrameConfigMap.get(HandleTypeEnum.SRC_MARK.getType()).get(0);
        sendTarConfig = handleTypeProviderFrameConfigMap.get(HandleTypeEnum.TAR_MARK.getType()).get(0);
        timeConfig = handleTypeProviderFrameConfigMap.get(HandleTypeEnum.TIME_LENGTH.getType()).get(0);
        dateConfig = handleTypeProviderFrameConfigMap.get(HandleTypeEnum.DATE_LENGTH.getType()).get(0);
        packageSeqConfig = handleTypeProviderFrameConfigMap.get(HandleTypeEnum.PACKAGE_SEQ.getType()).get(0);
    }

    /**
     * 解析数据
     */
    public abstract void parseHexData(String hexData);

    /**
     * 生成遥测格式
     */
    public abstract String generateTelemetryInstructionData(String sendData);

    /**
     * 生成心跳格式
     */
    public abstract String generateHeartBeatData();

    public abstract String generateTelemetryDemoData(String sendData);

    public abstract InformationTypeEnum getInformationType();

    public BProviderFrameConfig getSatelliteConfig() {
        return this.satelliteConfig;
    }

    public void setSatellite(BSatellite satellite) {
        this.satellite = satellite;
    }

    public BSatellite getSatellite(BSatellite satellite) {
        return this.satellite;
    }

}
