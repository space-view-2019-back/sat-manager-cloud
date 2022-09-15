package com.ht.cloud.bo.pkg;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.checksum.crc16.CRC16CCITTFalse;
import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.bo.frame.AlnesTypeTelemetryFrame;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.NumberSystemEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.regex.Matcher;

/**
 * @program: sat-manager-cloud
 * @description: 微厘类型的遥测包对象
 * @author: JiachengLai
 * @create: 2022-08-29
 **/

@Getter
@Setter
@Slf4j
public class AlnesTypeTelemetryPackage extends BaseTelemetryPackage {

    private String typeBin;                         // 信息类型（bin）
    private String lenBin;                          // 信息长度（bin）
    private String satelliteTimeBin;                // 信息星时（bin）
    private String dataBin;                         // 数据域（bin）

    private BPackage pkg;                           // 信息类型对应遥测包
    private Integer len;                            // 信息长度
    private LocalDateTime satelliteTime;            // 信息星时
    private List<BParam> params;                    // 遥测包对应遥测参数

    @JsonIgnore
    private AlnesTypeTelemetryFrame frame;          // 当前遥测包所属遥测帧

    private BSatellite satellite;                   // 当前卫星对象

    private Boolean delayFlag;                      // 延遥标志 true-延遥 false-实遥

    private Boolean valid;                          // 遥测包正确性标志

    /**
     * @param dataBin 遥测包数据(bin)
     */
    public AlnesTypeTelemetryPackage(AlnesTypeTelemetryFrame frame, String typeBin, String lenBin, String satelliteTimeBin, String dataBin) {
        this.frame = frame;
        this.satellite = frame.getSatellite();
        this.typeBin = typeBin;
        this.lenBin = lenBin;
        this.satelliteTimeBin = satelliteTimeBin;
        this.dataBin = dataBin;
        this.len = HexUtil.bin2Int(lenBin);
        this.delayFlag = frame.getRetransmitFlag();
        this.valid = this.validate();
    }


    @Override
    public List<BParamData> unpack(LocalDateTime paramInsertTime) {
        /* 遥测包校验 */
        if (!this.valid) {
            return new ArrayList<>();
        }

        /* 获取星时 */
        this.satelliteTime = parseSatelliteTime(this.satelliteTimeBin);

        /* 根据遥测数据包类型获取相应的遥测数据包内参数表 */
        Long satelliteId = satellite.getId();
        String satelliteCnName = satellite.getCnName();
        List<BParam> params = ServiceUtil.getCustomRedisService().getPkgParams(satelliteId, this.pkg.getPkgCode());
        if (CollectionUtil.isEmpty(params)) {
            log.error("[{}]无此类型包[{}]参数", satelliteCnName, this.pkg.getPkgCode());
            return new ArrayList<>();
        }

        /* 遥测包各参数解析 */
        int bParamListLength = params.size();
        List<BParamData> paramDataList = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch latch = new CountDownLatch(bParamListLength);

        /* 提取一些参数解析公共配置 */
        TelemetryParseConfig parseConfig = this.frame.getParseConfig();
        BParamData.SaveDataSource saveDataSource = BParamData.SaveDataSource.TD_ENGINE;

        /* 参数解析 */
        for (int i = 0; i < bParamListLength; i++) {
            int finalI = i;
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                BParam bParam = params.get(finalI);
                try {
                    ProtocolParam.ParamDataConfig paramDataConfig = new ProtocolParam.ParamDataConfig(
                            this.delayFlag, satelliteTime, parseConfig, saveDataSource);

                    ProtocolParam protocolParam = ProtocolParam.make(this.frame.getSatellite(), bParam, dataBin, NumberSystemEnum.BIN, paramDataConfig);
                    BParamData paramData = protocolParam.unpack();

                    if (ObjectUtil.isNotNull(paramData)) {
                        if (!this.delayFlag) {
                            // 仅缓存实遥数据
                            CacheUtil.cacheParamData(satelliteId, bParam.getId(), paramData);
                        }
                        paramDataList.add(paramData);
                    }
                } catch (Exception e) {
                    log.error(String.format("[%s]中参数[%s]解析异常", satelliteCnName, bParam.getParaCode()), e);
                } finally {
                    latch.countDown();
                }
            });
        }

        try {
            latch.await();
        } catch (Exception e) {
        }


        return paramDataList;
    }

    /**
     * 校验遥测包是否正确
     */
    public Boolean validate() {
        String typeHex = HexUtil.bin2Hex(this.typeBin);
        if (!validateTypeAndLen(this.satellite, this.typeBin, this.lenBin)) {
            return false;
        }
        Object pkgObj = ServiceUtil.serviceUtil.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPACKAGE_SATELLITEID_PKGFLAG_BPKG, this.satellite.getId()),
                typeHex
        );
        this.pkg = JacksonUtil.parseObject(pkgObj.toString(), BPackage.class);
        int pkgDataBinLen = this.len << 3;
        int dataBinLen = this.dataBin.length() + 80; // 信息类型+信息长度+信息时间=80b，信息长度包含（信息类型+信息长度+信息时间+信息内容）
        if (dataBinLen != pkgDataBinLen) {
            log.error("{}包类型({})数据长度[{}]与包长度[{}]不一致！", this.satellite.getCnName(), typeHex, dataBinLen, pkgDataBinLen);
            return false;
        }
        return true;
    }

    /**
     * 校验遥测包的类型与长度与数据库配置是否一致
     */
    public static Boolean validateTypeAndLen(BSatellite satellite, String typeBin, String lenBin) {
        String typeHex = HexUtil.bin2Hex(typeBin);
        Object pkgObj = ServiceUtil.serviceUtil.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPACKAGE_SATELLITEID_PKGFLAG_BPKG, satellite.getId()),
                typeHex
        );
        if (ObjectUtil.isNull(pkgObj)) {
            log.error("{}包类型({})不存在！", satellite.getCnName(), typeHex);
            return false;
        }
        BPackage pkg = JacksonUtil.parseObject(pkgObj, BPackage.class);
        int len = HexUtil.bin2Int(lenBin); // 信息类型+信息长度+信息时间=80b
        Integer pkgLen = pkg.getPkgLen();
        if (!pkgLen.equals(len)) {
            log.error("{}包类型({})包长度与数据库配置不一致，当前包长度[{}]，数据库配置包长度[{}]！", satellite.getCnName(), typeHex, len, pkgLen);
            return false;
        }
        return true;
    }

    /**
     * 提取遥测包信息
     *
     * @param
     * @return [0]-List<AlnesTypeTelemetryPackage> [1]-剩余包数据
     */
    public static Object[] extract(AlnesTypeTelemetryFrame frame, String dataBin) {
        List<AlnesTypeTelemetryPackage> pkgs = new ArrayList<>();
        String tempDataBin = dataBin;
        Integer tailStartIndex = null;
        Integer tailEndIndex = null;

        /* 判断数据是否有填充域 */
        String tailWithPaddingCharsRegex = (String) frame.getSatellite().getTelemetryParseConfig("遥测包包尾带填充域正则", String.class);
        Matcher matcher = RegexUtil.getMatcher(tailWithPaddingCharsRegex, dataBin);
        if (matcher.find()) {
            // 去除包尾和填充域
            tailStartIndex = matcher.start();
            tailEndIndex = matcher.end();
            dataBin = dataBin.substring(0, tailStartIndex);
        } else {
            /* 判断数据是否有包尾 */
            String pkgTailRegex = (String) frame.getSatellite().getTelemetryParseConfig("遥测包包尾正则", String.class);
            matcher = RegexUtil.getMatcher(pkgTailRegex, dataBin);
            if (matcher.find()) {
                // 去除包尾
                tailStartIndex = matcher.start();
                tailEndIndex = matcher.end();
                dataBin = dataBin.substring(0, tailStartIndex);
            }
        }

        /* 判断数据是否含有包头 */
        String pkgHeaderRegex = "^" + frame.getSatellite().getTelemetryParseConfig("遥测包包头正则", String.class);
        matcher = RegexUtil.getMatcher(pkgHeaderRegex, dataBin);
        if (matcher.find()) {
            // 去除包头
            dataBin = dataBin.substring(matcher.group().length());
        }

        /* 如果尾部不完整，遗留给下一帧 */
        if (ObjectUtil.isNull(tailStartIndex)) {
            return new Object[]{pkgs, tempDataBin};
        }

        /* 如果头尾完整校验平台遥测包CRC */
        BSatellite satellite = frame.getSatellite();
        // 去除0x5A填充域
        if (tailEndIndex - tailStartIndex > 80) {
            tempDataBin = tempDataBin.substring(0, tailStartIndex + 80);
        }
        // 校验CRC
        if (!validateCheckSum(tempDataBin)) {
            log.error("[{}]平台遥测包校验和校验失败！", satellite.getCnName());
            return new Object[]{pkgs, ""};
        }

        while (true) {
            /* 判断剩余数据是否含有信息类型与信息长度 */
            int dataBinLen = dataBin.length();
            if (dataBinLen < 32) {
                return new Object[]{pkgs, dataBin};
            }
            /* 提取信息类型与信息长度 */
            // 信息类型
            String typeBin = dataBin.substring(0, 16);
            // 信息长度
            String lenBin = dataBin.substring(16, 32);
            int len = HexUtil.bin2Int(lenBin) << 3;
            // 校验信息类型与长度
            if (!validateTypeAndLen(satellite, typeBin, lenBin)) {
                return new Object[]{pkgs, ""};
            }
            // 判断剩下的数据长度是否足够放下整个平台遥测信息
            if (dataBinLen < len) {
                return new Object[]{pkgs, dataBin};
            }
            // 截取信息时间
            String satTimeBin = dataBin.substring(32, 80);
            // 截取遥测信息数据
            String infoBin = dataBin.substring(80, len);
            pkgs.add(new AlnesTypeTelemetryPackage(frame, typeBin, lenBin, satTimeBin, infoBin));
            // 去除掉数据域中已处理平台遥测信息
            dataBin = dataBin.substring(len);
        }
    }

    /**
     * 将信息时间bin转为星时
     */
    public LocalDateTime parseSatelliteTime(String bin) {
        LocalDateTime baseTime = (LocalDateTime) satellite.getTelemetryParseConfig("星时基准时间", LocalDateTime.class);
        String satTimeRegex = (String) satellite.getTelemetryParseConfig("信息时间正则", String.class);
        Matcher matcher = RegexUtil.getMatcher(satTimeRegex, bin);
        matcher.find();
        Long week = HexUtil.bin2Long(matcher.group(1));
        Long second = HexUtil.bin2Long(matcher.group(2));
        Long millionSecond = HexUtil.bin2Long(matcher.group(3));
        LocalDateTime satelliteTime = baseTime.plusWeeks(week)
                .plusSeconds(second)
                .plusNanos(millionSecond * 1000000)
                .plusHours(8);
        /* 将星时放入缓存 */
        ServiceUtil.serviceUtil.redisService.hSet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satellite.getId())
                , this.frame.getRetransmitFlag() ? "delayedSatelliteTime" : "satelliteTime"
                , DateUtil.format(satelliteTime, "yyyy-MM-dd HH:mm:ss.SSS"), 600);
        return satelliteTime;
    }

    /**
     * 校验CRC
     */
    public static Boolean validateCheckSum(String dataBin) {
        int dataBinLen = dataBin.length();
        String calcDataBin = dataBin.substring(8, dataBinLen - 16);
        CRC16CCITTFalse crc16CCITTFalse = new CRC16CCITTFalse();
        crc16CCITTFalse.update(HexUtil.binToBytes(calcDataBin));
        long checkSum = crc16CCITTFalse.getValue();
        return checkSum == HexUtil.bin2Long(dataBin.substring(dataBinLen - 16));
    }
}
