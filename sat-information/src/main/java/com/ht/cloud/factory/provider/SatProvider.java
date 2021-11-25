package com.ht.cloud.factory.provider;

import java.time.LocalDateTime;
import java.util.List;

import org.apache.commons.lang3.StringUtils;

import com.ht.cloud.bo.InstructionData;
import com.ht.cloud.bo.SecretKey;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.SatInfoGlobalConstant;
import com.ht.cloud.entity.BProviderFrameConfig;
import com.ht.cloud.enums.InformationTypeEnum;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.utils.CalculateUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.vo.ProviderInfoType;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class SatProvider extends BaseProvider {
    
    private InformationTypeEnum typeEnum;

    @Override
    public void parseHexData(String hexData) {
        super.hexData = hexData;
        if(getIsSourceData()) {
            //直连遥测
            super.telemetryData = hexData;
            typeEnum = InformationTypeEnum.TELEMETRY;
            stationBitMark = provider.getSrcMark();
            log.info("Port:{}==>>>>>>>>>>直连遥测",this.providerTcp.getPort());
            return;
        }
        StringBuffer logBuffer = new StringBuffer();
        String infoTypeHex =transBitValue(
            StrUtil.subWithLength(hexData, infoTypeConfig.getCodeOffset(), infoTypeConfig.getCodeLength()));
        ProviderInfoType proInfo = hexInfoTypeMap.get(infoTypeHex);
        if (null == proInfo) {
            throw new RuntimeException("数据格式错误，请检查！！！！！！！！\n 消息类型："+infoTypeHex+"数据内容\n"+hexData);
        }
        logBuffer.append(provider.getName()).append("#### ");
        if (null != satellite) {
            logBuffer.append(satellite.getCnName()).append("#### ");
        }
        logBuffer.append(ProviderTcpTypeEnum.getEnum(providerTcp.getType()).getDesc()).append("#### ");
        typeEnum = InformationTypeEnum.getEnum(proInfo.getType());
        logBuffer.append(String.format(LOG_FORMFAT, infoTypeConfig.getName(), infoTypeHex, typeEnum.getDesc()));
        if (InformationTypeEnum.HEARTBEAT.equals(typeEnum)) {
//            log.info(logBuffer.toString());
            return;
        }
        String dataLengthHex = transBitValue(
            StrUtil.subWithLength(hexData, dataLenthConfig.getCodeOffset(), dataLenthConfig.getCodeLength()));
        Integer dataLength = Integer.valueOf(dataLengthHex, 16);
        logBuffer.append(String.format(LOG_FORMFAT, dataLenthConfig.getName(), dataLengthHex, dataLength));

        String sendTarHex =
            transBitValue(StrUtil.subWithLength(hexData, sendTarConfig.getCodeOffset(), sendTarConfig.getCodeLength()));
        logBuffer.append(String.format(LOG_FORMFAT, sendTarConfig.getName(), sendTarHex, sendTarHex));
        
        String sendSrcHex =
            transBitValue(StrUtil.subWithLength(hexData, sendSrcConfig.getCodeOffset(), sendSrcConfig.getCodeLength()));
        logBuffer.append(String.format(LOG_FORMFAT, sendSrcConfig.getName(), sendSrcHex, sendSrcHex));
        
        String dateHex = transBitValue(StrUtil.subWithLength(hexData, dateConfig.getCodeOffset(), dateConfig.getCodeLength()));
        logBuffer.append(String.format(LOG_FORMFAT, dateConfig.getName(), dateHex, dateHex));

        String timeHex = transBitValue(StrUtil.subWithLength(hexData, timeConfig.getCodeOffset(), timeConfig.getCodeLength()));
        logBuffer.append(String.format(LOG_FORMFAT, timeConfig.getName(), timeHex, timeHex));

        String pckageSeqHex =transBitValue(
            StrUtil.subWithLength(hexData, packageSeqConfig.getCodeOffset(), packageSeqConfig.getCodeLength()));
        logBuffer.append(String.format(LOG_FORMFAT, packageSeqConfig.getName(), pckageSeqHex, pckageSeqHex));

        String telemetryDataInfoHex = StrUtil.subWithLength(hexData,
            dataLenthConfig.getCodeOffset() + dataLenthConfig.getCodeLength(), dataLength << 1);
        telemetryDataInfoHex = transData(telemetryDataInfoHex,dataLength);
        
        List<BProviderFrameConfig> infoTypeConfig = proInfo.getHandle();
        switch (typeEnum) {
            case TELEMETRY:
            case TELEMETRY_PLAYBACK:
                for (BProviderFrameConfig providerConfig : infoTypeConfig) {
                    if (providerConfig.getCodeLength() != -1) {
                        String valHex = StrUtil.subWithLength(telemetryDataInfoHex, providerConfig.getCodeOffset(),
                            providerConfig.getCodeLength());
                        logBuffer.append(String.format(LOG_FORMFAT, providerConfig.getName(), valHex, valHex));
                    } else {
                        int telEndIndex = telemetryDataInfoHex.length() - providerConfig.getCodeOffset();
                        String telHexData = StrUtil.subWithLength(telemetryDataInfoHex, providerConfig.getCodeOffset(),telEndIndex);
                        super.telemetryData = telHexData;
                        String splitHdr =  StrUtil.subWithLength(telHexData, 0, 8);
                        if(!SatInfoGlobalConstant.SPLIT_1ACFFC1D.equals(splitHdr)) {
                            super.telemetryData = SatInfoGlobalConstant.SPLIT_1ACFFC1D.concat(StrUtil.subWithLength(telemetryDataInfoHex, providerConfig.getCodeOffset(),telEndIndex-8));
                        }
//                        log.info("{} {}", providerConfig.getName(), telemetryData);
                    }
                }
                this.stationBitMark = sendSrcHex;
                break;
            case ACK:
//            case SMALL_COMPARE:
                BProviderFrameConfig ackConfig = infoTypeConfig.get(0);
                String hexAckData = 
                    StrUtil.subWithLength(telemetryDataInfoHex, ackConfig.getCodeOffset(), ackConfig.getCodeLength());
                super.isSuccessAck = "CC".equals(hexAckData);
                logBuffer.append(String.format(LOG_FORMFAT, ackConfig.getName(), hexAckData, isSuccessAck));
                break;
            default:
                // 其他的先不处理
                break;
        }
        log.info("Port:{}==>>>>>>>>>>{}",this.providerTcp.getPort(),logBuffer.toString());
    }

    @Override
    public InstructionData generateTelemetryInstructionData(String sendData) {
     // 目标地址,天链使用配置地址，其他使地面站来源地址
        String tarHex = provider.getTarMark();
        if(!provider.getIsUseTarMark()) {
            String statcionKey =
                String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION,getSatellite().getId()).concat("send");
            tarHex  =  ServiceUtil.util.redisService.get(statcionKey).toString();
        }
        InstructionData insData = new InstructionData(tarHex);
        if(getIsSourceData()) {
            //直连遥测不需要包装，直接发送
            insData.setSendData(sendData);
            return insData;
        }
        ProviderInfoType proInfo = hexInfoTypeMap.get(infoTypeMap.get(InformationTypeEnum.INSTRUCTION.getCode()));
        /* 遥控信息格式 */
        LocalDateTime now = LocalDateTime.now();
        // 小环结果
        StringBuffer telemetryHexData = new StringBuffer(transBitValue(proInfo.getHandle().get(0).getHandleDetail())); // 小环结果
        // 遥控指令长度
        telemetryHexData.append(transBitValue(HexUtil.toFixedLengthHexString(Long.valueOf(sendData.length() >> 1),
            proInfo.getHandle().get(1).getCodeLength())));
        // 发令日期
        telemetryHexData.append(transBitValue(getTodaySumDateHex(now, proInfo.getHandle().get(2).getCodeLength())));// 发令日期
        // 发令时间
        telemetryHexData.append(transBitValue(proInfo.getHandle().get(3).getHandleDetail()));
        // 遥控指令
        telemetryHexData.append(sendData);
        String satHex = getCatalogNumber();
        //指令包装生成
        insData.setSendData(generateData(satHex,tarHex,InformationTypeEnum.INSTRUCTION, telemetryHexData.toString(), now,true));
        return insData;
    }

    @Override
    public InformationTypeEnum getInformationType() {
        return this.typeEnum;
    }

    @Override
    public String generateHeartBeatData() {
        if(getIsSourceData()) {
            return "11";
        }
        /* 心跳信息格式 */
        LocalDateTime now = LocalDateTime.now();
        StringBuffer telemetryHexData = new StringBuffer(); // 小环结果1字节
        telemetryHexData.append(transBitValue(getTodaySumMinutesHex(now, timeConfig.getCodeLength())));// 时间4字节
        String satHex = provider.getHeartbeatMark();
        //如果为空，则用卫星两行作为标记
        if(StringUtils.isEmpty(satHex)) {
            satHex = getCatalogNumber();
        }
        return generateData(satHex,provider.getTarMark(),InformationTypeEnum.HEARTBEAT, telemetryHexData.toString(), now,false);
    }

    private String generateData(String satHex,String tarHex,InformationTypeEnum typeEnum, String telemetryData, LocalDateTime now,Boolean needEncrypt) {
        StringBuffer dataBlock = new StringBuffer();
        // 卫星标识
        dataBlock.append(transBitValue(satHex));
        // 信源地址
        dataBlock.append(transBitValue(provider.getSrcMark()));
        // 目标地址
        dataBlock.append(transBitValue(tarHex));
        // 数据标志
        dataBlock.append(transBitValue(infoTypeMap.get(typeEnum.getCode())));
        // 包序号
        dataBlock.append(
            transBitValue(HexUtil.toFixedLengthHexString(getPackageSequence(), packageSeqConfig.getCodeLength())));
        // 天链要求保留
        if(reserveConfig != null) {
            dataBlock.append(transBitValue(reserveConfig.getHandleDetail()));
        }
        // 日期
        dataBlock.append(transBitValue(getTodaySumDateHex(now, dateConfig.getCodeLength())));
        // 时间
        dataBlock.append(transBitValue(getTodaySumMinutesHex(now, timeConfig.getCodeLength())));
        Integer dataLength = telemetryData.length() >> 1;
        // 数据域长度
        dataBlock.append(transBitValue(HexUtil.toFixedLengthHexString(dataLength.longValue(), dataLenthConfig.getCodeLength())));
        //数据域
        dataBlock.append(needEncrypt ? transData(telemetryData,dataLength):telemetryData);
        return dataBlock.toString();
    }

    @Override
    public String generateTelemetryDemoData(String telemetryData) {
        LocalDateTime now = LocalDateTime.now();
        StringBuffer telemetryHexData = new StringBuffer();
        telemetryHexData.append("01").append(HexUtil.reverseHex(getTodaySumMinutesHex(now, timeConfig.getCodeLength())))
            .append(telemetryData);
        String satHex = getCatalogNumber();
        return generateData(satHex,provider.getTarMark(),InformationTypeEnum.TELEMETRY, telemetryHexData.toString(), now,true);
    }

    @Override
    public String getPramaValHex(String pramaVal) {
         return transBitValue(pramaVal);
    }
    
    private String getXorForHex(String telemetryHexData, Integer dataLength) {
        Object keyObj = ServiceUtil.util.redisService.hGet(RedisGlobalConstant.HASH_SMC_INFORMATION_SECRET_KEY_PROVIDER_ID,provider.getId().toString());
        SecretKey keyInfo  =  JacksonUtil.parseObject(keyObj.toString(), SecretKey.class);
        String xorInfo = CalculateUtil.xorForHex(telemetryHexData, keyInfo.getKey());
        log.info("加密前信息{} \r\n 使用密钥{}加解密，\r\n 加解密之后的数据为{}",telemetryHexData,keyInfo.getKey(),xorInfo);
        return xorInfo;
    }
    
    private String transData(String val, Integer dataLength) {
        if(SatInfoGlobalConstant.ENCRYPTION_XORFORHEX.equals(provider.getEncryptionType())) {
            return getXorForHex(val,dataLength);
         }
        return val;
    }
    
    public static void main(String[] args) {
        SecretKey keyInfo  =  new SecretKey("474100AC");
        String telemetryHexData = "F055000000FB1EFFFFFFFFAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAB51369177C5450140F946C1C6F1E90EB90EB90EB90EB90EBC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC5BEC52A75787D";
        String xorInfo = CalculateUtil.xorForHex(telemetryHexData, keyInfo.getKey());
        log.info("\r\n加密前信息{} \r\n 使用密钥{}加解密，\r\n 加解密之后的数据为{}",telemetryHexData,keyInfo.getKey(),xorInfo);
    }
}
