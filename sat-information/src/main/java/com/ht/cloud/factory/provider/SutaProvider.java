package com.ht.cloud.factory.provider;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BProviderFrameConfig;
import com.ht.cloud.utils.CalculateUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.vo.enums.InformationTypeEnum;

import cn.hutool.core.date.LocalDateTimeUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class SutaProvider extends BaseProvider {

    private InformationTypeEnum typeEnum;

    // private Map<String,BSatellite> cacheSatelliteMap = new ConcurrentHashMap<>();

    @Override
    public void parseHexData(String hexData) {
        super.hexData = hexData;
        StringBuffer logBuffer = new StringBuffer();
        String infoTypeHex =
            StrUtil.subWithLength(hexData, infoTypeConfig.getCodeOffset(), infoTypeConfig.getCodeLength());
        typeEnum = InformationTypeEnum.getEnum(infoTypeHex);
        logBuffer.append(String.format(LOG_FORMFAT, infoTypeConfig.getName(), infoTypeHex, typeEnum.getDesc()));

        // String satHex =
        // StrUtil.subWithLength(hexData, satelliteConfig.getCodeOffset(), satelliteConfig.getCodeLength());
        // satellite = cacheSatelliteMap.get(satHex);
        // if(null == satellite) {
        // //从redis里面拿，并放入内存
        // satellite = ServiceUtil.util.satelliteService.getEntityByCatalogNumber(Integer.decode("0x" +
        // satHex).toString());
        // cacheSatelliteMap.put(satHex, satellite);
        // }
        // logBuffer.append(String.format(LOG_FORMFAT, satelliteConfig.getName(), satHex,
        // satellite.getCatalogNumber()));

        String dataLengthHex =
            StrUtil.subWithLength(hexData, dataLenthConfig.getCodeOffset(), dataLenthConfig.getCodeLength());
        Integer dataLength = Integer.decode(dataLengthHex);
        logBuffer.append(String.format(LOG_FORMFAT, dataLenthConfig.getName(), dataLengthHex, dataLength));

        String sendTarHex =
            StrUtil.subWithLength(hexData, sendTarConfig.getCodeOffset(), sendTarConfig.getCodeLength());
        logBuffer.append(String.format(LOG_FORMFAT, sendTarConfig.getName(), sendTarHex, sendTarHex));

        String sendSrcHex =
            StrUtil.subWithLength(hexData, sendSrcConfig.getCodeOffset(), sendSrcConfig.getCodeLength());
        logBuffer.append(String.format(LOG_FORMFAT, sendTarConfig.getName(), sendSrcHex, sendSrcHex));

        String dateHex = StrUtil.subWithLength(hexData, dateConfig.getCodeOffset(), dateConfig.getCodeLength());
        logBuffer.append(String.format(LOG_FORMFAT, dateConfig.getName(), dateHex, dateHex));

        String timeHex = StrUtil.subWithLength(hexData, timeConfig.getCodeOffset(), timeConfig.getCodeLength());
        logBuffer.append(String.format(LOG_FORMFAT, timeConfig.getName(), timeHex, timeHex));

        String pckageSeqHex =
            StrUtil.subWithLength(hexData, packageSeqConfig.getCodeOffset(), packageSeqConfig.getCodeLength());
        logBuffer.append(String.format(LOG_FORMFAT, packageSeqConfig.getName(), pckageSeqHex, pckageSeqHex));
        log.info(logBuffer.toString());
        Map<String, List<BProviderFrameConfig>> infoTypeDetailMap = JacksonUtil.parseObject(
            infoTypeConfig.getHandleDetail(), new TypeReference<HashMap<String, List<BProviderFrameConfig>>>() {});
        String telemetryDataInfoHex = StrUtil.subWithLength(hexData,
            dataLenthConfig.getCodeOffset() + dataLenthConfig.getCodeLength(), dataLength);

        // 用密钥进行异或解密字符串
        // telemetryDataInfoHex = getXorForHex(telemetryDataInfoHex, dataLength);

        List<BProviderFrameConfig> infoTypeConfig = infoTypeDetailMap.get(infoTypeHex);

        switch (typeEnum) {
            case TELEMETRY:
            case TELEMETRY_PLAYBACK:
                for (BProviderFrameConfig providerConfig : infoTypeConfig) {
                    if (providerConfig.getCodeLength() != -1) {
                        String valHex = StrUtil.subWithLength(telemetryDataInfoHex, providerConfig.getCodeOffset(),
                            providerConfig.getCodeLength());
                        log.info(String.format(LOG_FORMFAT, providerConfig.getName(), valHex, valHex));
                    } else {
                        String telHexData = StrUtil.subWithLength(telemetryDataInfoHex, providerConfig.getCodeOffset(),
                            telemetryDataInfoHex.length() - providerConfig.getCodeOffset());
                        log.info("{} {}", providerConfig.getName(), telHexData);
                        super.telemetryData = telHexData;
                    }
                }
                break;
            case ACK:
                BProviderFrameConfig ackConfig = infoTypeConfig.get(0);
                String hexAckData =
                    StrUtil.subWithLength(telemetryDataInfoHex, ackConfig.getCodeOffset(), ackConfig.getCodeLength());
                log.info("{} {}", ackConfig.getName(), hexAckData);
                super.isSuccessAck = HexUtil.hex2Bin("CC").equals(HexUtil.hex2Bin(hexAckData));
            default:
                // 其他的先不处理
                break;
        }
    }

    @Override
    public String generateTelemetryInstructionData(String sendData) {
        StringBuffer dataBlock = new StringBuffer();
        dataBlock.append(HexUtil.toFixedLengthHexString(Long.valueOf(satellite.getCatalogNumber()),
            satelliteConfig.getCodeLength()));
        dataBlock.append(provider.getSrcMark()); // 信源地址
        dataBlock.append(provider.getTarMark()); // 目标地址
        dataBlock.append(InformationTypeEnum.INSTRUCTION.getHexCode());
        dataBlock.append(HexUtil.toFixedLengthHexString(getPackageSequence(), packageSeqConfig.getCodeLength())); // 包序号
        LocalDateTime now = LocalDateTime.now();
        dataBlock.append(getTodaySumDateHex(now, dateConfig.getCodeLength()));
        dataBlock.append(getTodaySumMinutesHex(now, timeConfig.getCodeLength()));
        /* 遥控信息格式 */
        StringBuffer telemetryHexData = new StringBuffer("10"); // 小环结果1字节
        // 遥控指令长度 4字节
        telemetryHexData.append(
            HexUtil.toFixedLengthHexString(Long.valueOf(sendData.length() >> 1), dataLenthConfig.getCodeLength()));
        telemetryHexData.append(getTodaySumDateHex(now, dateConfig.getCodeLength()));// 发令日期2字节
        telemetryHexData.append("FFFFFFFF");// 固定填 0xFFFFFFFF，表示立即发送遥控帧,4字节
        telemetryHexData.append(sendData); // 遥控指令
        Integer dataLength = telemetryHexData.length() >> 1;
        dataBlock.append(HexUtil.toFixedLengthHexString(dataLength.longValue(), dataLenthConfig.getCodeLength()));
        // dataBlock.append(getXorForHex(telemetryHexData.toString(), dataLength));
        dataBlock.append(telemetryHexData);
        return dataBlock.toString();
    }

    private String getXorForHex(String telemetryHexData, Integer dataLength) {
        String dataEncryptKey = "11111111";
        String xorKey = dataEncryptKey.substring(0, dataLength % 8);
        return CalculateUtil.xorForHex(telemetryHexData, xorKey);
    }

    private Long getPackageSequence() {
        String redisKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_PROVIDER_PACKAGE_SEQUENCE,
            getProvider().getEnName());
        Long pckSeq = ServiceUtil.util.redisService.incr(redisKey, 1);
        return CalculateUtil.circleAdd(pckSeq, 0, Long.valueOf(packageSeqConfig.getHandleDetail()));
    }

    @Override
    public InformationTypeEnum getInformationType() {
        return this.typeEnum;
    }

    private String getTodaySumDateHex(LocalDateTime time, Integer length) {
        LocalDateTime satrt = LocalDateTimeUtil.parse(dateConfig.getHandleDetail(), "yyyy-MM-dd");
        Duration duration = Duration.between(satrt, time);
        return HexUtil.toFixedLengthHexString(duration.toDays(), length);
    }

    /**
     * 当日零时开始累积的毫秒值，量化单位0.1ms
     * 
     * @param time
     * @return
     */
    private String getTodaySumMinutesHex(LocalDateTime time, Integer length) {
        LocalDateTime satrt = LocalDateTimeUtil.parse(LocalDateTimeUtil.format(time, "yyyy-MM-dd"), "yyyy-MM-dd");
        Duration duration = Duration.between(satrt, time);
        return HexUtil.toFixedLengthHexString(duration.toMinutes() * 10, length);
    }

    @Override
    public String generateTelemetryDemoData(String sendData) {
        StringBuffer dataBlock = new StringBuffer();
        dataBlock.append(HexUtil.toFixedLengthHexString(Long.valueOf(satellite.getCatalogNumber()),
            satelliteConfig.getCodeLength()));
        dataBlock.append(provider.getSrcMark()); // 信源地址
        dataBlock.append(provider.getTarMark()); // 目标地址
        dataBlock.append(InformationTypeEnum.TELEMETRY.getHexCode());
        dataBlock.append(HexUtil.toFixedLengthHexString(1, packageSeqConfig.getCodeLength())); // 包序号
        LocalDateTime now = LocalDateTime.now();
        dataBlock.append(getTodaySumDateHex(now, dateConfig.getCodeLength()));
        dataBlock.append(getTodaySumMinutesHex(now, timeConfig.getCodeLength()));
        /* 遥控信息格式 */
        StringBuffer telemetryHexData = new StringBuffer(); // 小环结果1字节
        // 遥控指令长度 4字节
        telemetryHexData.append("01");
        telemetryHexData.append(getTodaySumMinutesHex(now, timeConfig.getCodeLength()));// 北京时当日积秒
        telemetryHexData.append(sendData); // 遥控指令
        Integer dataLength = telemetryHexData.length() >> 1;
        dataBlock.append(HexUtil.toFixedLengthHexString(dataLength.longValue(), dataLenthConfig.getCodeLength()));
        // dataBlock.append(getXorForHex(telemetryHexData.toString(), dataLength));
        dataBlock.append(telemetryHexData);
        return dataBlock.toString();
    }

    @Override
    public String generateHeartBeatData() {
        StringBuffer dataBlock = new StringBuffer();
        dataBlock.append(HexUtil.toFixedLengthHexString(Long.valueOf(satellite.getCatalogNumber()),
            satelliteConfig.getCodeLength()));
        dataBlock.append(provider.getSrcMark()); // 信源地址
        dataBlock.append(provider.getTarMark()); // 目标地址
        dataBlock.append(InformationTypeEnum.INSTRUCTION.getHexCode());
        dataBlock.append(HexUtil.toFixedLengthHexString(getPackageSequence(), packageSeqConfig.getCodeLength())); // 包序号
        LocalDateTime now = LocalDateTime.now();
        dataBlock.append(getTodaySumDateHex(now, dateConfig.getCodeLength()));
        dataBlock.append(getTodaySumMinutesHex(now, timeConfig.getCodeLength()));
        /* 心跳信息格式 */
        StringBuffer telemetryHexData = new StringBuffer(); // 小环结果1字节
        telemetryHexData.append(getTodaySumDateHex(now, dateConfig.getCodeLength()));// 发令日期2字节
        Integer dataLength = telemetryHexData.length() >> 1;
        dataBlock.append(HexUtil.toFixedLengthHexString(dataLength.longValue(), dataLenthConfig.getCodeLength()));
        // dataBlock.append(getXorForHex(telemetryHexData.toString(), dataLength));
        dataBlock.append(telemetryHexData);
        return dataBlock.toString();
    }

}
