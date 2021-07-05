package com.ht.cloud.factory.provider;

import java.time.LocalDateTime;
import java.util.List;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BProviderFrameConfig;
import com.ht.cloud.enums.InformationTypeEnum;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.vo.ProviderInfoType;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class YuXingProvider extends BaseProvider {

    private InformationTypeEnum typeEnum;

    @Override
    public void parseHexData(String hexData) {
        super.hexData = hexData;
        StringBuffer logBuffer = new StringBuffer();
        String infoTypeHex =
            StrUtil.subWithLength(hexData, infoTypeConfig.getCodeOffset(), infoTypeConfig.getCodeLength());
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
        String sendTarHex =
            StrUtil.subWithLength(hexData, sendTarConfig.getCodeOffset(), sendTarConfig.getCodeLength());
        logBuffer.append(String.format(LOG_FORMFAT, sendTarConfig.getName(), sendTarHex, sendTarHex));
        
        String sendSrcHex =
            StrUtil.subWithLength(hexData, sendSrcConfig.getCodeOffset(), sendSrcConfig.getCodeLength());
        logBuffer.append(String.format(LOG_FORMFAT, sendSrcConfig.getName(), sendSrcHex, sendSrcHex));
        
        String dateHex = StrUtil.subWithLength(hexData, dateConfig.getCodeOffset(), dateConfig.getCodeLength());
        logBuffer.append(String.format(LOG_FORMFAT, dateConfig.getName(), dateHex, dateHex));

        String timeHex = StrUtil.subWithLength(hexData, timeConfig.getCodeOffset(), timeConfig.getCodeLength());
        logBuffer.append(String.format(LOG_FORMFAT, timeConfig.getName(), timeHex, timeHex));

        String pckageSeqHex =
            StrUtil.subWithLength(hexData, packageSeqConfig.getCodeOffset(), packageSeqConfig.getCodeLength());
        logBuffer.append(String.format(LOG_FORMFAT, packageSeqConfig.getName(), pckageSeqHex, pckageSeqHex));

        String dataLengthHex =
            StrUtil.subWithLength(hexData, dataLenthConfig.getCodeOffset(), dataLenthConfig.getCodeLength());
        Integer dataLength = Integer.valueOf(dataLengthHex, 16);
        logBuffer.append(String.format(LOG_FORMFAT, dataLenthConfig.getName(), dataLengthHex, dataLength));

        String telemetryDataInfoHex = StrUtil.subWithLength(hexData,
            dataLenthConfig.getCodeOffset() + dataLenthConfig.getCodeLength(), dataLength << 1);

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
                        String telHexData = StrUtil.subWithLength(telemetryDataInfoHex, providerConfig.getCodeOffset(),
                            telemetryDataInfoHex.length() - providerConfig.getCodeOffset());
                        // log.info("{} {}", providerConfig.getName(), telHexData);
                        super.telemetryData = telHexData;
                    }
                }
                this.stationBitMark = sendSrcHex;
                break;
            case ACK:
                BProviderFrameConfig ackConfig = infoTypeConfig.get(0);
                String hexAckData =
                    StrUtil.subWithLength(telemetryDataInfoHex, ackConfig.getCodeOffset(), ackConfig.getCodeLength());
                super.isSuccessAck = "CC".equals(hexAckData);
                logBuffer.append(String.format(LOG_FORMFAT, ackConfig.getName(), hexAckData, isSuccessAck));
            default:
                // 其他的先不处理
                break;
        }
        log.info(logBuffer.toString());
    }

    @Override
    public String generateTelemetryInstructionData(String sendData) {
        ProviderInfoType proInfo = hexInfoTypeMap.get(infoTypeMap.get(InformationTypeEnum.INSTRUCTION.getCode()));
        /* 遥控信息格式 */
        LocalDateTime now = LocalDateTime.now();
        // 小环结果
        StringBuffer telemetryHexData = new StringBuffer(proInfo.getHandle().get(0).getHandleDetail()); // 小环结果
        // 遥控指令长度
        telemetryHexData.append(HexUtil.toFixedLengthHexString(Long.valueOf(sendData.length() >> 1),
            proInfo.getHandle().get(1).getCodeLength()));
        // 发令日期
        telemetryHexData.append(getTodaySumDateHex(now, proInfo.getHandle().get(2).getCodeLength()));// 发令日期
        // 发令时间
        telemetryHexData.append(proInfo.getHandle().get(3).getHandleDetail());
        // 遥控指令
        telemetryHexData.append(sendData);
        // 目标地址
        String statcionKey =
            String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_PROVIDER_SATELLITE_STATION, getProvider().getId(),getSatellite().getId());
        String srcHex  =  ServiceUtil.util.redisService.get(statcionKey).toString();
       
        return generateData(srcHex,InformationTypeEnum.INSTRUCTION, telemetryHexData.toString(), now);
    }

    @Override
    public InformationTypeEnum getInformationType() {
        return this.typeEnum;
    }

    @Override
    public String generateHeartBeatData() {
        /* 心跳信息格式 */
        LocalDateTime now = LocalDateTime.now();
        StringBuffer telemetryHexData = new StringBuffer(); // 小环结果1字节
        telemetryHexData.append(getTodaySumDateHex(now, dateConfig.getCodeLength()));// 发令日期2字节
        return generateData(provider.getTarMark(),InformationTypeEnum.HEARTBEAT, telemetryHexData.toString(), now);
    }

    private String generateData( String tarHex,InformationTypeEnum typeEnum, String telemetryData, LocalDateTime now) {
        StringBuffer dataBlock = new StringBuffer();
        // 卫星标识
        dataBlock.append(HexUtil.toFixedLengthHexString(Long.valueOf(satellite.getStationCatalogNumber()),
            satelliteConfig.getCodeLength()));
        // 信源地址
        dataBlock.append(provider.getSrcMark());
        // 目标地址
        dataBlock.append(tarHex);
        // 信息类别
        dataBlock.append(infoTypeMap.get(typeEnum.getCode()));
        // 包序号
        dataBlock.append(HexUtil.toFixedLengthHexString(getPackageSequence(), packageSeqConfig.getCodeLength())); // 包序号
        // 日期
        dataBlock.append(getTodaySumDateHex(now, dateConfig.getCodeLength()));
        // 时间
        dataBlock.append(getTodaySumMinutesHex(now, timeConfig.getCodeLength()));
        Integer dataLength = telemetryData.length() >> 1;
        // 数据域长度
        dataBlock.append(HexUtil.toFixedLengthHexString(dataLength.longValue(), dataLenthConfig.getCodeLength()));
        // 数据域
        dataBlock.append(telemetryData);
        // dataBlock.append(getXorForHex(telemetryData, dataLength));
        return dataBlock.toString();
    }

    /*private String getXorForHex(String telemetryHexData, Integer dataLength) {
        String dataEncryptKey = "11111111";
        String xorKey = dataEncryptKey.substring(0, dataLength % 8);
        return CalculateUtil.xorForHex(telemetryHexData, xorKey);
    }*/

    @Override
    public String generateTelemetryDemoData(String telemetryData) {
        LocalDateTime now = LocalDateTime.now();
        StringBuffer telemetryHexData = new StringBuffer();
        telemetryHexData.append("01").append(getTodaySumMinutesHex(now, timeConfig.getCodeLength()))
            .append(telemetryData);
        String srcHex  =  "02185821";
        return generateData(srcHex,InformationTypeEnum.TELEMETRY, telemetryHexData.toString(), now);
    }

    @Override
    public String getPramaValHex(String pramaVal) {
         return pramaVal;
    }

}
