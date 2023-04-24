package com.ht.cloud.bo.pkg;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.io.checksum.crc16.CRC16CCITTFalse;
import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.bo.frame.AlnesTypeTelemetryFrame;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.NumberSystemEnum;
import com.ht.cloud.enums.SaveDataSource;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IRedisService;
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
    public BPackageData unpack(LocalDateTime paramInsertTime) {
        /* 根据遥测数据包类型获取相应的遥测数据包内参数表 */
        Long satelliteId = satellite.getId();

        /* 遥测包校验 */
        if (!this.valid) {
            return null;
        }

        /* 获取星时 */
        this.satelliteTime = parseSatelliteTime(this.satelliteTimeBin);
        if (ObjectUtil.isNull(this.satelliteTime)) {
            return null;
        }

        /* 包星时相同智能累加 */
        fixSatelliteTime();

        String satelliteCnName = satellite.getCnName();
        List<BParam> params = ServiceUtil.getCustomRedisService().getPkgParams(satelliteId, this.pkg.getPkgCode());
        if (CollectionUtil.isEmpty(params)) {
            log.error("[{}]无此类型包[{}]参数", satelliteCnName, this.pkg.getPkgCode());
            return null;
        }
        /* ait基础库配置参数解析位置时是从6B开始的，把星时直接算到数据域中了 */
        dataBin = satelliteTimeBin + dataBin;

        // 提取一些参数解析公共配置
        TelemetryParseConfig parseConfig = this.frame.getParseConfig();

        BPackageData pkgData = new BPackageData();
        pkgData.setPackageData(dataBin);
        pkgData.setDelayFlag(delayFlag);
        pkgData.setPackageId(pkg.getId());
        pkgData.setBPackage(pkg);
        pkgData.setSatelliteId(this.frame.getSatelliteId());
        pkgData.setTaskId(parseConfig.getTelemetryPlanId());
        pkgData.setInsertTime(parseConfig.getFrameInsertTime());
        pkgData.setValidFlag(valid);
        pkgData.setSatelliteTime(this.satelliteTime);

        /* 需要解析参数时，再进行解析 */
        if(parseConfig.isParseParam()){
            /* 遥测包各参数解析 */
            int bParamListLength = params.size();
            List<BParamData> paramDataList = Collections.synchronizedList(new ArrayList<>());
            final CountDownLatch latch = new CountDownLatch(bParamListLength);
            /* 提取一些参数解析公共配置 */
            SaveDataSource saveDataSource = SaveDataSource.TD_ENGINE;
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
                                TelemetryCacheUtil.cacheParamData(satelliteId, bParam.getId(), paramData);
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
            pkgData.setParamDataList(paramDataList);
        }
        return pkgData;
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

        if (satelliteTime.isAfter(LocalDateTime.now().plusDays(1))) {
            log.error("包数据星时错误{},已丢弃！", DateUtil.formatAccurately(satelliteTime));
            return null;
        }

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

    /**
     * 平台遥测信息(hex)重组装为遥测帧(hex)
     */
    public static String repackageToFrame(Long satelliteId, Boolean delayFlag, List<String> packageHexList) {
        /* 获取卫星 */
        BSatellite satellite = ServiceUtil.getCustomRedisService().getSatellite(satelliteId);
        if (ObjectUtil.isNull(satellite)) {
            throw new RuntimeException(String.format("平台遥测包组帧错误，卫星id[%s]不存在！", satelliteId));
        }
        String platformPackageHex = repackageToPlatformPackage(satellite, packageHexList);
        return repackageToFrame(satellite, delayFlag, platformPackageHex);
    }

    /**
     * 平台遥测包(hex)重组装为遥测帧(hex)
     */
    public static String repackageToFrame(BSatellite satellite, Boolean delayFlag, String platformPackageHex) {
        /* 获取包头目的节点ID与源节点ID */
        String sourceNodeIdBin = (String) satellite.getTelemetryParseConfig("包源节点ID", String.class);

        /* 组装帧数据域 */
        // m_pdu头（2B）=保留字+第一整包头指针
        String mpduHeaderHex = StrUtil.repeat("0", 4);
        // m_pdu域（1008B）
        String mpduDataHex = StrUtil.padAfter(platformPackageHex, 1008 << 1, "5A");
        // 数据帧
        String frameDataHex = mpduHeaderHex + mpduDataHex;

        /* 组装帧同步头 */
        String frameHeaderHex = "1ACFFC1D";

        /* 组装帧主导头 */
        String frameLeadingHeaderBin = StrUtil.concat(true,
                "01", // 帧版本号
                sourceNodeIdBin, // 发送节点ID
                "000001", // 虚拟信道，固定值
                StrUtil.repeat("0", 16), // 虚拟信道帧计数
                delayFlag ? "1" : "0", // 回放标识，默认0-实时帧
                "0", // 虚拟帧计数使用标识
                "00", // 保留
                "0000", // 虚拟帧计数循环
                StrUtil.repeat("0", 16) // 主导头差错控制
        );

        /* 组装帧 */
        return frameHeaderHex + HexUtil.bin2Hex(frameLeadingHeaderBin) + frameDataHex + "0000";
    }

    /**
     * 将平台遥测信息(hex)重新打包为平台遥测包(Hex)
     */
    public static String repackageToPlatformPackage(BSatellite satellite, List<String> packageHexList) {
        /* 获取包头目的节点ID与源节点ID */
        String targetNodeIdBin = (String) satellite.getTelemetryParseConfig("包目的节点ID", String.class);
        String sourceNodeIdBin = (String) satellite.getTelemetryParseConfig("包源节点ID", String.class);

        /* 平台遥测信息重新组装为平台遥测包 */
        // 计算平台遥测信息们的长度
        int pkgsByteLen = packageHexList.stream().mapToInt(String::length).sum() >> 1;
        // 包数据域不能大于482Byte
        if (pkgsByteLen > 482) {
            throw new RuntimeException("遥测包组平台遥测包错误，包数据域不能大于482Byte！");
        }
        // 平台遥测信息重新组装为包数据域
        StringBuilder dataBinBuilder = new StringBuilder();
        packageHexList.forEach(pkgHex -> dataBinBuilder.append(HexUtil.hex2Bin(pkgHex)));
        String dataBin = dataBinBuilder.toString();
        // 生成对应平台包包头
        String header = StrUtil.concat(true,
                "000", // 版本号
                "11111", // 保留字
                targetNodeIdBin, // 目的节点ID
                sourceNodeIdBin, // 源节点ID
                "0", // 保留字
                "11", // 优先级标识
                "00101", // 保留字
                HexUtil.toFixedLengthBinString(20 + pkgsByteLen + 10, 16), // 包长度（2B），包头（20B）+数据域+包尾（10B）
                StrUtil.repeat("0", 16), // 发送包序号（2B），全0
                StrUtil.repeat("0", 80) //保留字(10B)，全0
        );
        // 生成平台包包尾
        String tailReservedWord = StrUtil.repeat("0", 64); //保留字(8B)，全0
        CRC16CCITTFalse crc16CCITTFalse = new CRC16CCITTFalse();
        crc16CCITTFalse.update(HexUtil.binToBytes(header.substring(8) + dataBin + tailReservedWord));
        String tailCrc = HexUtil.hex2Bin(crc16CCITTFalse.getHexValue(true).toUpperCase());

        // 返回平台遥测包
        return HexUtil.bin2Hex(header + dataBin + tailReservedWord + tailCrc);
    }

    /**
     * 判断包星时是否重复，重复自动累加1ms
     */
    private void fixSatelliteTime() {
        String pkgId = this.getPkg().getId().toString();
        IRedisService redisService = ServiceUtil.serviceUtil.redisService;
        String accurateSatTime = DateUtil.formatAccurately(this.satelliteTime);
        Object satTimeCountObj = redisService.hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_PKG_SATTIME, pkgId), accurateSatTime);
        if (ObjectUtil.isNull(satTimeCountObj)) {
            /* 不存在重复星时帧 */
            log.info("遥测包[{}]星时缓存值为空！", pkgId);
            redisService.hSet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_PKG_SATTIME, pkgId), accurateSatTime, 1, 60);
        } else {
            /* 存在星时重复帧 */
            int count = Integer.parseInt(satTimeCountObj.toString());
            this.satelliteTime = this.satelliteTime.plusNanos(count * 1000000L);
            redisService.hSet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_PKG_SATTIME, pkgId), accurateSatTime, ++count, 60);
            log.info("遥测包[{}]星时重复+1ms，原来[{}],现在[{}]", pkgId, accurateSatTime, DateUtil.formatAccurately(this.satelliteTime));
        }
    }
}
