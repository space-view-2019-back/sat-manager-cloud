package com.ht.cloud.factory.provider;

import com.ht.cloud.bo.InstructionData;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderFrameConfig;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.InformationTypeEnum;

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
        baseProvider = new SatProvider();
        this.provider = provider;
        baseProvider.loadProviderConfig(provider);
    }

    public InstructionData generateTelemetryInstructionData(String sendData) {
        return baseProvider.generateTelemetryInstructionData(sendData);
    }

    public String generateHeartBeatData() {
        return baseProvider.generateHeartBeatData();
    }
    
    public String generateTelemetryDemoData(String hexData) {
        return baseProvider.generateTelemetryDemoData(hexData);
    }

    public void parseHexData(String hexData) {
        baseProvider.parseHexData(hexData);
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
    
    public String getPramaValHex(String pramaVal) {
        return baseProvider.getPramaValHex(pramaVal);
    } 
    public String getStationBitMark() {
        return baseProvider.getStationBitMark();
    } 
    
    public void setProviderTcp(BProviderTcp providerTcp) {
        baseProvider.setProviderTcp(providerTcp);
    }
    
    public String getSatHex() {
        return baseProvider.getSatHex();
    }
    
    public Boolean isSourceData() {
        return baseProvider.getIsSourceData();
    }
    
    public Long getServiceId() {
       return baseProvider.getProviderTcp().getId();
    }
}
