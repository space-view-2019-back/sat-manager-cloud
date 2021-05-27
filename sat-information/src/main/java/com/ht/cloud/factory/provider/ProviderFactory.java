package com.ht.cloud.factory.provider;

import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderFrameConfig;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.vo.enums.InformationTypeEnum;
import lombok.Getter;

@Getter
public class ProviderFactory {

    private BProvider provider;

    private BaseProvider baseProvider;

    public ProviderFactory(BProvider provider, String hexData) {
        this(provider);
        baseProvider.parseHexData(hexData);
    }

    public ProviderFactory(BProvider provider) {
        String pkg = "com.ht.cloud.factory.provider.";
        String className = provider.getEnName() + "Provider";
        String classPath = pkg + className;
        try {
            baseProvider = (BaseProvider)Class.forName(classPath).newInstance();
        } catch (Exception e) {
            throw new RuntimeException(String.format("构造供应商生成类时，构造的供应商生成类(%s)不存在", classPath));
        }
        this.provider = provider;
        baseProvider.loadProviderConfig(provider);
    }

    public String generateTelemetryInstructionData(String sendData) {
        return baseProvider.generateTelemetryInstructionData(sendData);
    }

    public String generateHeartBeatData() {
        return baseProvider.generateHeartBeatData();
    }

    public void parseHexData(String hexData) {
        baseProvider.parseHexData(hexData);
    }

    public String generateTelemetryDemoData(String sendData) {
        return baseProvider.generateTelemetryDemoData(sendData);
    }

    public InformationTypeEnum getInformationType() {
        return baseProvider.getInformationType();
    }

    public String getTelemetryData() {
        return baseProvider.getTelemetryData();
    }

    public BSatellite getSatellite() {
        return baseProvider.getSatellite();
    }

    public BProviderFrameConfig getSatelliteConfig() {
        return baseProvider.getSatelliteConfig();
    }

    public void setSatellite(BSatellite satellite) {
        baseProvider.setSatellite(satellite);
    }

    public Boolean isSuccessAck() {
        return baseProvider.getIsSuccessAck();
    }

}
