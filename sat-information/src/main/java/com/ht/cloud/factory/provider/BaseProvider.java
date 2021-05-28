package com.ht.cloud.factory.provider;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderFrameConfig;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.HandleTypeEnum;
import com.ht.cloud.enums.InformationTypeEnum;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.vo.ProviderInfoType;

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
    
    protected Map<String,ProviderInfoType> hexInfoTypeMap = new HashMap<>();//十六进制信息类别对应的处理方法
    protected Map<String,String> infoTypeMap = new HashMap<>(); //信息类别对应的十六进制字符串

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
        hexInfoTypeMap = JacksonUtil.parseObject(infoTypeConfig.getHandleDetail(), new TypeReference<Map<String,ProviderInfoType>>() {});
        hexInfoTypeMap.forEach((key,val)->{
            infoTypeMap.put(val.getType(), key);
        });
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

    public static void main(String[] args) {
        List<BProviderFrameConfig> handle = new ArrayList<BProviderFrameConfig>();
        
        BProviderFrameConfig cfg = new BProviderFrameConfig();
        cfg.setCodeOffset(1);
        handle.add(cfg);
        
        BProviderFrameConfig cfg2 = new BProviderFrameConfig();
        cfg2.setCodeOffset(3);
        handle.add(cfg2);
        Map<String,ProviderInfoType> test = new HashMap<String, ProviderInfoType>();
        test.put("001", new ProviderInfoType("1111",handle));
        test.put("002", new ProviderInfoType("22222",handle));
        System.out.println(JacksonUtil.toJsonString(test));
        
        Map<String,ProviderInfoType> ret = JacksonUtil.parseObject("{\"00100603\":{\"type\":\"telemetry\",\"handle\":[{\"name\":\"状态码\",\"codeOffset\":0,\"codeLength\":2},{\"name\":\"时标\",\"codeOffset\":2,\"codeLength\":8},{\"name\":\"遥测帧信息\",\"codeOffset\":10,\"codeLength\":-1}]},\"00100604\":{\"type\":\"telemetry_playback\",\"handle\":[{\"name\":\"状态码\",\"codeOffset\":0,\"codeLength\":2},{\"name\":\"时标\",\"codeOffset\":2,\"codeLength\":8},{\"name\":\"遥测帧信息\",\"codeOffset\":10,\"codeLength\":-1}]},\"00100605\":{\"type\":\"instruction\",\"handle\":[{\"name\":\"小环结果返回\",\"codeLength\":2,\"handleDetail\":\"10\"},{\"name\":\"遥控指令长度\",\"codeLength\":8},{\"name\":\"发令日期\",\"codeLength\":4},{\"name\":\"发令时间\",\"handleDetail\":\"FFFFFFFF\"}]},\"00060001\":{\"type\":\"heartbeat\",\"handle\":[]},\"00050101\":{\"type\":\"ack\",\"handle\":[{\"name\":\"遥控发令结果\",\"codeOffset\":0,\"codeLength\":2}]}}", new TypeReference<Map<String,ProviderInfoType>>() {});
        System.out.println(ret.size());
    }
}
