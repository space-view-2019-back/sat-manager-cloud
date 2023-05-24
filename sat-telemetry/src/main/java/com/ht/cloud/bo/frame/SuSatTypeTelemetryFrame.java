package com.ht.cloud.bo.frame;

/**
 * @program: sat-manager-cloud
 * @description: 苏丹一号类型的遥测帧
 * @author: JiachengLai
 * @create: 2021-03-16
 **/

import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.bo.pkg.SuSatTypeTelemetryPackage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.enums.CheckSumDataTypeEnum;
import com.ht.cloud.enums.RadixEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * 和苏丹一号同一类型的遥测帧 使用此类处理，格式如下：
 * 帧同步码|卫星识别码|固定遥测区|帧计数|主导头|帧数据域|差错控制域
 */
@Slf4j
@Getter
@Setter
@NoArgsConstructor
public class SuSatTypeTelemetryFrame extends BaseTelemetryFrame {
    @JsonIgnore
    private String frame;                                           // 遥测帧数据(Hex)

    /* 遥测帧内容 */
    @JsonIgnore
    private String header;                                          // 帧同步头,帧头(Bin)
    @JsonIgnore
    private String identificationCode;                              // 卫星识别码(Bin)
    @JsonIgnore
    private String fixedPackageData;                                // 固定遥测区(Bin)
    @JsonIgnore
    private String frameCountBin;                                   // 帧计数(Bin)
    @JsonIgnore
    private String packageHeaderIndex;                              // 主导头指针(从0开始)，Bin
    @JsonIgnore
    private String encryptedData;                                   // 帧数据域(加扰)，Bin
    @JsonIgnore
    private String decryptedData;                                   // 帧数据域(未加扰)，Bin
    @JsonIgnore
    private String allPackageData;                                  // 将要被处理的数据("截取掉无用数据的数据"或与"上一遥测帧剩余数据拼接后的数据"，未加扰)，二进制

    @JsonIgnore
    private Boolean isValid;                                        // 遥测帧是否CRC校验成功
    @JsonIgnore
    private String checkSum;                                        // 差错控制域，Bin

    @JsonIgnore
    private SuSatTypeTelemetryFrame preFrame;                       // 前一连续遥测帧

    @JsonIgnore
    private String fixedPackageCode;                                // 固定遥包包代号，Bin
    @JsonIgnore
    private SuSatTypeTelemetryPackage fixedPackage;                 // 固定遥测包（实时）
    @JsonIgnore
    private SuSatTypeTelemetryPackage lastFramePackage;             // 前一帧遗留下来的遥测包
    @JsonIgnore
    private List<SuSatTypeTelemetryPackage> delayedFixedPackages;   // 固定遥测包（延时）
    @JsonIgnore
    private List<SuSatTypeTelemetryPackage> packages;               // 帧数据域中包含的遥测数据包

    @JsonIgnore
    private Integer packageHeaderLength;                            // 遥测包主导头Bin长度

    @JsonIgnore
    private LocalDateTime satelliteTime;

    public SuSatTypeTelemetryFrame(TcpDataMessage message) {
        this.satelliteId = message.getSatelliteId();

        /* 设置遥测帧解析配置 */
        this.parseConfig = message.getParseConfig();
        if (ObjectUtil.isNull(this.parseConfig.getFrameInsertTime())) {
            LocalDateTime now = LocalDateTime.now();
            this.parseConfig.setFrameInsertTime(now);
        }
        this.insertTime = parseConfig.getFrameInsertTime();

        /* 获取当前星详情与解析规则 */
        this.satellite = ServiceUtil.getCustomRedisService().getSatellite(satelliteId);
        this.satelliteCnName = this.satellite.getCnName();

        /* 获取包主导头长度 */
        this.packageHeaderLength = (Integer) satellite.getTelemetryParseConfig("包主导头bit长度", Integer.class);

        /* 设置帧数据 */
        this.frame = message.getMessage();

        /* 输出解析日志 */
        log.info("实时遥测：{} 卫星[{}]开始遥测帧解析[{}]", message.getRealtimeData(), this.satelliteCnName, frame);
    }

    @Override
    public void unpack() throws Exception {
        final TimeInterval timer = new TimeInterval(true);
        timer.start("遥测解析计时");
        /* 校验遥测帧是否重复 */
        if (super.isDuplicated(this.satelliteId, this.frame)) {
            log.info("{}遥测帧{}重复，已抛弃！", satelliteCnName, frame);
            return;
        }
        /* 提取数据 */
        timer.start("遥测帧提取");
        this.extract();
        log.info(String.format("遥测帧提取:%s ms", DateUtil.nano2ms(timer.interval("遥测帧提取"))));
        /* 数据解密及校验 */
        timer.start("遥测帧解密&CRC计算");
        this.isValid = this.decryptAndVerify();
        if (!this.isValid) {
            // 校验不通过，抛弃
            return;
        }
        log.info(String.format("遥测帧解密&CRC计算:%s ms", DateUtil.nano2ms(timer.interval("遥测帧解密&CRC计算"))));

        /* 判断遥测帧连续性，并进行相应操作 */
        this.verifyContinuity();

        /* 判断当前帧帧数据域有无数据包 */
        timer.start("遥测帧拆包");
        if (!this.checkPackageDataEmpty()) {
            // 遥测帧拆包
            this.getTelemetryPackage();
        }
        log.info(String.format("遥测帧拆包:%s ms", DateUtil.nano2ms(timer.interval("遥测帧拆包"))));

        /* 输出拆出的遥测包 */
        timer.start("遥测包打印");
        this.printPackages();
        log.info(String.format("遥测包打印:%s ms", DateUtil.nano2ms(timer.interval("遥测包打印"))));

        /* 遥测包解析 */
        timer.start("遥测包解析");
        HealthCheckMessageBO frameMessage = this.unpackPackages();
        log.info(String.format("遥测包解析:%s ms", DateUtil.nano2ms(timer.interval("遥测包解析"))));

        /* 缓存当前帧到Redis，作为下一帧遥测帧的上一帧遥测帧信息 */
        timer.start("遥测帧Cache");
        SuSatTypeTelemetryFrame preFrame = this.getPreFrame();
        if (ObjectUtil.isNotNull(preFrame)) {
            // 避免循环引用问题
            preFrame.setPreFrame(null);
        }
        this.cacheTelemetryFrame(this);
        log.info(String.format("遥测帧Cache:%s ms", DateUtil.nano2ms(timer.interval("遥测帧Cache"))));

        /* 生成自定义参数（全为实时遥测） */
        timer.start("自定义参数解析计时");
        ProtocolParam.ParamDataConfig paramDataConfig = new ProtocolParam.ParamDataConfig(
                false, satelliteTime, parseConfig, null);
        List<BPackageData> customizedPackageDatas = this.produceCustomizedParamDatas(this.satellite, paramDataConfig);
        frameMessage.getPackageDataList().addAll(customizedPackageDatas);

        log.info(String.format("生产自定义参数:%s ms", DateUtil.nano2ms(timer.interval("自定义参数解析计时"))));
        /* 发送解析后数据到MQ中 */
        timer.start("发送健康判读消息计时");
        this.sendHealthCheckMessage(frameMessage);
        log.info(String.format("发送健康判读:%s ms", DateUtil.nano2ms(timer.interval("发送健康判读消息计时"))));

        /* 日志输出 */
        log.info("遥测帧解析耗时:{} ms", DateUtil.nano2ms(timer.interval("遥测解析计时")));
    }

    public void extract() {
        String frameRegex = (String) this.satellite.getTelemetryParseConfig("遥测帧正则", String.class);
        Matcher matcher = RegexUtil.getMatcher(frameRegex, HexUtil.hex2Bin(frame));
        if (!matcher.find()) {
            throw new RuntimeException("传入数据中不存在遥测帧信息");
        }
        this.header = matcher.group(1);
        this.identificationCode = matcher.group(2);
        this.fixedPackageData = matcher.group(3);
        this.frameCountBin = matcher.group(4);
        this.packageHeaderIndex = matcher.group(5);
        this.encryptedData = matcher.group(6);
        this.checkSum = matcher.group(7);
    }

    public Boolean decryptAndVerify() {
        boolean isValid = true;
        /* 正式环境一般传入加扰数据，这里对未加扰数据也做兼容处理 */
        // 数据解扰
        this.decrypt();
        /* 判断数据是否正确 */
        if (!this.verifyCheckSum()) {// 数据不正常，说明数据可能是未加扰数据
            String temp = this.decryptedData;
            this.decryptedData = this.encryptedData;
            this.encryptedData = temp;
            // 再次计算
            if (!this.verifyCheckSum()) {
                isValid = false;
                log.info("{}帧{},差错控制域错误", this.satelliteCnName, this.frame);
            }
        }
        return isValid;
    }

    public void decrypt() {
        /* SuSatTypeTelemetry解密方法为双字节异或 */
        String xorKey = (String) this.satellite.getTelemetryParseConfig("异或码(hex)", String.class);
        this.decryptedData = CalculateUtil.xor(this.encryptedData, RadixEnum.BIN, xorKey, RadixEnum.HEX, RadixEnum.BIN);
    }

    public boolean verifyCheckSum() {
        return this.checkSum.equals(CalculateUtil.calcCheckSumForBin(this.produceCheckSumCalcData()));
    }

    public String produceCheckSumCalcData() {
        String checkSumDataType = (String) this.satellite.getTelemetryParseConfig("校验码数据类型", String.class);
        CheckSumDataTypeEnum checkSumDataTypeEnum = CheckSumDataTypeEnum.getEnumByType(checkSumDataType);

        String data;
        switch (checkSumDataTypeEnum) {
            case DECRYPTED_DATA:
                data = this.decryptedData;
                break;
            case ENCRYPTED_DATA:
                data = this.encryptedData;
                break;
            default:
                throw new RuntimeException("差错控制域所用数据类型错误！");
        }
        return StrUtil.concat(
                true,
                this.header,
                this.identificationCode,
                this.fixedPackageData,
                this.frameCountBin,
                this.packageHeaderIndex,
                data);
    }

    public Boolean checkContinuous() {
        this.frameCount = HexUtil.toIntDec(this.frameCountBin, RadixEnum.BIN);
        /* 获取上一帧数据 */
        Object preFrameJson = super.getTelemetryFrame(this.satelliteId);
        if (preFrameJson == null || StrUtil.isEmpty(preFrameJson.toString())) {
            return false;
        }
        this.preFrame = JacksonUtil.parseObject(preFrameJson.toString(), SuSatTypeTelemetryFrame.class);
        /* 计算帧计数循环最大值 */
        int circleNum = 2 << (this.frameCountBin.length() - 1);
        /* 判断遥测帧是否连续 */
        if (CalculateUtil.circleAdd(this.preFrame.getFrameCount(), 1, circleNum) == this.frameCount) {
            return true;
        }
        this.preFrame = null;
        return false;
    }

    @Override
    public void verifyContinuity() {
        /* 如果遥测帧连续 */
        if (this.checkContinuous()) {
            String preFrameRemainingData = this.preFrame.getLeftData();
            if (StrUtil.isNotEmpty(preFrameRemainingData)
                    && StrUtil.isNotEmpty(preFrameRemainingData.replaceAll("10101010", ""))) {
                // 与上一遥测帧剩余数据拼接
                this.allPackageData = preFrameRemainingData + this.decryptedData;
                return;
            }
        }
        /* 如果不连续或上一帧遗留数据不是遥测包主导头，则截取掉主导头指针前数据 */
        int packageHeaderIndexDec = HexUtil.toIntDec(this.packageHeaderIndex, RadixEnum.BIN);// 当前帧起始包index
        this.allPackageData = this.decryptedData.substring(packageHeaderIndexDec << 3);
    }

    public Boolean checkPackageDataEmpty() {
        String emptyFramePackageHeaderIndex = (String) this.satellite.getTelemetryParseConfig("空帧主导头(bin)", String.class);
        return emptyFramePackageHeaderIndex.equals(this.packageHeaderIndex);
    }

    public void getTelemetryPackage() {
        this.packages = new ArrayList<>();
        this.delayedFixedPackages = new ArrayList<>();

        /* 先将固定遥测区数据转为固定遥测包 */
        this.fixedPackage = this.getFixedTelemetryPackage();

        /* 解析遥测帧数据域的内容为遥测包 */
        int count = 0;
        for (; ; ) {
            /* 判断剩余空间是否足够存放包主导头 */
            if (!this.hasNextPackageHeader(this.allPackageData)) {
                this.leftData = this.allPackageData;
                break;
            }
            /* 获取遥测包内容并校验 */
            String packageFormat = (String) this.satellite.getTelemetryParseConfig("遥测包正则", String.class);
            Matcher pkgMatcher = RegexUtil.getMatcher(packageFormat, this.allPackageData);
            if (!pkgMatcher.find()) {
                /* 遥测包格式不正确 直接返回 */
                break;
            }
            /* 设置遥测包数据 */
            SuSatTypeTelemetryPackage pkg = new SuSatTypeTelemetryPackage();
            pkg.setFrame(this);
            // 包识别部分
            pkg.setVersion(pkgMatcher.group(1));
            pkg.setType(pkgMatcher.group(2));
            pkg.setSubHeaderSign(pkgMatcher.group(3));
            String packageContentType = pkgMatcher.group(4);
            pkg.setPackageContentType(packageContentType);
            String delayFlag = StrUtil.sub(packageContentType, 0, 1);
            pkg.setDelayFlag(delayFlag);
            pkg.setDelayed("1".equals(delayFlag));
            String packageType = packageContentType.substring(packageContentType.length() - 8);
            pkg.setPackageType(packageType);
            // 包顺序控制
            pkg.setGroupSign(pkgMatcher.group(5));
            pkg.setPackageCount(pkgMatcher.group(6));
            String packageLen = pkgMatcher.group(7);
            pkg.setPackageLen(packageLen);
            int packageDataBinLen = (HexUtil.toIntDec(packageLen, RadixEnum.BIN) + 1) << 3;
            String packageData = StrUtil.subWithLength(this.allPackageData, this.packageHeaderLength, packageDataBinLen);
            pkg.setPackageData(packageData);
            /* 判断当前遥测包类型 */
            String packageTypeHex = HexUtil.bin2Hex(packageType);
            Object pkgObj = ServiceUtil.serviceUtil.redisService.hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPACKAGE_SATELLITEID_PKGFLAG_BPKG, this.satelliteId), packageTypeHex);
            if (pkgObj == null) {// 若包类型不存在则直接截取掉这部分包数据 然后continue
                log.error("{}包类型({})不存在", this.satelliteCnName, packageTypeHex);
                this.allPackageData = this.allPackageData.substring(this.packageHeaderLength + packageDataBinLen);
                continue;
            }
            pkg.setSatelliteCnName(this.satelliteCnName);
            pkg.setPkg(JacksonUtil.parseObject(pkgObj.toString(), BPackage.class)); // 设置对应的bPkg

            /* 判断剩余空间是否够存放一个完整的遥测包 */
            if (this.allPackageData.length() < this.packageHeaderLength + packageDataBinLen) {
                this.leftData = this.allPackageData;
                break;
            } else {
                if (this.fixedPackageCode.equals(packageType)) {
                    this.delayedFixedPackages.add(pkg);
                } else if (ObjectUtil.isNotNull(this.preFrame) && StrUtil.isNotBlank(this.preFrame.getLeftData()) && count == 0) {
                    /* 若与上一帧连续，且上一帧有包数据遗留 */
                    this.lastFramePackage = pkg;
                } else {
                    this.packages.add(pkg);
                }
                /* 去除已拆包数据 */
                this.allPackageData = this.allPackageData.substring(this.packageHeaderLength + packageDataBinLen);
            }
            count++;
        }
    }

    @Override
    public void printPackages() {
        List<SuSatTypeTelemetryPackage> outputPackages = new ArrayList<>();
        if (ObjectUtil.isNotNull(this.lastFramePackage)) {
            outputPackages.add(this.lastFramePackage);
        }
        outputPackages.add(this.fixedPackage);
        outputPackages.addAll(this.delayedFixedPackages);
        outputPackages.addAll(this.packages);
        List<String> pkgDescList = outputPackages.stream()
                .map(e -> (e.isDelayed() ? "延时" : "实时") + e.getPkg().getPkgDesc())
                .collect(Collectors.toList());
        log.info("卫星[{}]拆包成功，共拆出[{}]个包：{}", this.satelliteCnName, pkgDescList.size(), pkgDescList);
    }

    /**
     * 获取实时固定遥测包
     */
    private SuSatTypeTelemetryPackage getFixedTelemetryPackage() {
        /* 获取对应星固定遥测包的包代号 */
        this.fixedPackageCode = (String) this.satellite.getTelemetryParseConfig("固定遥测包代号(bin)", String.class);
        Object pkgObj = ServiceUtil.serviceUtil.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPACKAGE_SATELLITEID_PKGFLAG_BPKG, this.satelliteId), HexUtil.bin2Hex(this.fixedPackageCode));
        SuSatTypeTelemetryPackage pkg = new SuSatTypeTelemetryPackage();
        pkg.setFrame(this);
        pkg.setPackageType(this.fixedPackageCode);
        pkg.setDelayed(false);
        pkg.setDelayFlag("0");
        pkg.setPackageData(this.fixedPackageData);
        pkg.setSatelliteCnName(this.satelliteCnName);
        pkg.setPkg(JacksonUtil.parseObject(pkgObj.toString(), BPackage.class)); // 设置对应的bPkg
        return pkg;
    }

    /**
     * 遥测帧数据域中是否还有遥测包
     */
    private boolean hasNextPackageHeader(String restData) {
        return restData.length() > this.packageHeaderLength;
    }

    /**
     * 遥测包解析
     */
    @Override
    public HealthCheckMessageBO unpackPackages() {
        /* 定义存储实遥和延遥数据List */
        List<BPackageData> packageDataList = Collections.synchronizedList(new ArrayList<>());
        List<BPackageData> delayedPackageDataList = Collections.synchronizedList(new ArrayList<>());

        /* 解析上一帧遗留包，位置不能变，否则星时不对 */
        BPackageData lastFramePackageData = this.unpackLastFramePackage();
        if (ObjectUtil.isNotEmpty(lastFramePackageData)) {
            if (this.lastFramePackage.isDelayed()) {
                delayedPackageDataList.add(lastFramePackageData);
            } else {
                packageDataList.add(lastFramePackageData);
            }
        }

        /* 解析当前帧固定遥测包，位置不能变，必须先解析固定遥测包，否则星时不对 */
        BPackageData fixedPackageDatas = this.unpackFixedPackages(); // 这段代码位置不能变
        packageDataList.add(fixedPackageDatas);

        LocalDateTime frameInsertTime = parseConfig.getFrameInsertTime();
        /* 解析除延时固定遥测包之外的其他包 */
        Boolean skipDelayedPackage = parseConfig.getSkipDelayedPackage();

        /* 解析延时固定遥测包，按顺序解，因为可能上一帧有一个，当前帧又有一个，延遥星时用当前帧的 */
        if (!skipDelayedPackage) {
            this.delayedFixedPackages.forEach(pkg -> {
                delayedPackageDataList.add(pkg.unpack(frameInsertTime));
            });
        }

        Long telemetryPlanId = parseConfig.getTelemetryPlanId();
        CountDownLatch countDownLatch = new CountDownLatch(this.packages.size());
        this.packages.forEach(pkg -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                boolean delayed = pkg.isDelayed();
                // 判断是否跳过延遥
                if (skipDelayedPackage && delayed) {
                    countDownLatch.countDown();
                    return;
                }
                // 解析普通包（非固定遥测、非上一帧遗留）
                try {
                    BPackageData unpackedData = pkg.unpack(frameInsertTime);
                    /* 空包直接丢了 */
                    if (ObjectUtil.isNotNull(unpackedData)) {
                        if (delayed) {
                            delayedPackageDataList.add(unpackedData);
                        } else {
                            packageDataList.add(unpackedData);
                        }
                    }
                } catch (Exception e) {
                    log.error("遥测包解析失败！", e);
                } finally {
                    countDownLatch.countDown();
                }
            });
        });
        try {
            countDownLatch.await();
        } catch (Exception e) {
            e.printStackTrace();
        }

        /* 获取当前帧星时 */
        this.satelliteTime = ServiceUtil.getCustomRedisService().getSatelliteTime(satelliteId);

        /* 生产BFrameData */
        BFrameData frameData = new BFrameData();
        frameData.setFrameData(this.frame);
        frameData.setDelayFlag(0);
        frameData.setSatelliteTime(this.satelliteTime);
        frameData.setInsertTime(frameInsertTime);
        frameData.setSatelliteId(this.satelliteId);
        frameData.setValidFlag(isValid);
        frameData.setTaskId(telemetryPlanId);
        frameData.setFrameCount(frameCount);

        /* 组装FrameMessageBO */
        HealthCheckMessageBO frameMsg = new HealthCheckMessageBO();
        frameMsg.setSatelliteId(this.satelliteId);
        frameMsg.setPackageDataList(packageDataList);
        frameMsg.setDelayedPackageDataList(delayedPackageDataList);
        frameMsg.setSatelliteTime(this.satelliteTime);
        frameMsg.setFrameInsertTime(frameInsertTime);
        frameMsg.setFrameData(frameData);
        frameMsg.setParseConfig(parseConfig);

        return frameMsg;
    }

    /**
     * 解析前一帧遗留下来的遥测包
     */
    private BPackageData unpackLastFramePackage() {
        if (ObjectUtil.isNull(this.lastFramePackage)) {
            return null;
        }
        /* 如果需要跳过延时遥测解析且遗留包为延遥包，直接返回空List */
        if (parseConfig.getSkipDelayedPackage() && this.lastFramePackage.isDelayed()) {
            return null;
        }
        return this.lastFramePackage.unpack(this.preFrame.getInsertTime());
    }

    /**
     * 解析固定遥测包
     */
    private BPackageData unpackFixedPackages() {
        return this.fixedPackage.unpack(this.getParseConfig().getFrameInsertTime());
    }
}
