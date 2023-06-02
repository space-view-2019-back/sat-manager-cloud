package com.ht.cloud.bo.frame;

/**
 * @program: sat-manager-cloud
 * @description: 苏丹一号类型的遥测帧
 * @author: JiachengLai
 * @create: 2021-03-16
 **/

import cn.hutool.core.date.TimeInterval;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.HealthCheckMessageBO;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.bo.pkg.SuSatTypeTelemetryPackage;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.enums.CheckSumDataTypeEnum;
import com.ht.cloud.enums.RadixEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.impl.CacheService;
import com.ht.cloud.utils.CalculateUtil;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.StrUtil;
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

/**
 * 和苏丹一号同一类型的遥测帧 使用此类处理，格式如下：
 * 帧同步码|卫星识别码|固定遥测区|帧计数|主导头|帧数据域|差错控制域
 */
@Slf4j
@Getter
@Setter
@NoArgsConstructor
public class SuSatTypeTelemetryFrame extends BaseTelemetryFrame {
    private String frame;                                           // 遥测帧数据(Hex)

    /* 遥测帧内容 */
    private String header;                                          // 帧同步头,帧头(Bin)
    private String identificationCode;                              // 卫星识别码(Bin)
    private String fixedPackageData;                                // 固定遥测区(Bin)
    private String frameCountBin;                                   // 帧计数(Bin)
    private String packageHeaderIndex;                              // 主导头指针(从0开始)，Bin
    private String encryptedData;                                   // 帧数据域(加扰)，Bin
    private String decryptedData;                                   // 帧数据域(未加扰)，Bin
    private String allPackageData;                                  // 将要被处理的数据("截取掉无用数据的数据"或与"上一遥测帧剩余数据拼接后的数据"，未加扰)，二进制

    private Boolean isValid;                                        // 遥测帧是否CRC校验成功
    private String checkSum;                                        // 差错控制域，Bin

    private SuSatTypeTelemetryFrame preFrame;                       // 前一连续遥测帧
    private SuSatTypeTelemetryPackage.PackageSearchResult packageSearchResult; // 遥测帧中搜索出的遥测包

    private LocalDateTime satelliteTime;

    private Integer packageDataSearchIndex = 0;

    private Double unzipFrameCost;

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
        this.satellite = CacheService.getSatellite(satelliteId);
        this.satelliteCnName = this.satellite.getCnName();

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

        /* 进行遥测帧拆包 */
        timer.start("遥测帧拆包");
        this.unzipFrame();
        this.unzipFrameCost = DateUtil.nano2ms(timer.interval("遥测帧拆包"));
        log.info(String.format("遥测帧拆包:%s ms", this.unzipFrameCost));

        /* 遥测包解析 */
        timer.start("遥测包解析");
        HealthCheckMessageBO frameMessage = this.unpackPackages();
        log.info(String.format("遥测包解析:%s ms", DateUtil.nano2ms(timer.interval("遥测包解析"))));

        /* 缓存当前帧到Redis，作为下一帧遥测帧的上一帧遥测帧信息 */
        CacheService.cacheSuSatTypeTelemetryFrame(this);

        /* 生成自定义参数（全为实时遥测） */
        timer.start("自定义参数解析计时");
        ProtocolParam.ParamDataConfig paramDataConfig = new ProtocolParam.ParamDataConfig(
                this.parseConfig.getTelemetryPlanId(),
                false, satelliteTime, this.parseConfig.getFrameInsertTime(),
                null);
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
        Matcher matcher = CacheService.getFramePattern(this.satelliteId).matcher(HexUtil.hex2Bin(frame));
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
        TimeInterval timer = new TimeInterval(true);
        // 数据解扰
        timer.start("遥测帧解扰");
        this.decrypt();
        log.info(String.format("遥测帧解扰:%s ms", DateUtil.nano2ms(timer.interval("遥测帧解扰"))));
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
        if ("09D7".equals(xorKey)) {
            this.decryptedData = CalculateUtil.xorFor09D7(this.encryptedData);
            return;
        }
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
        this.preFrame = CacheService.getSuSatTypeTelemetryFrame(this.satelliteId);
        if (this.preFrame == null) {
            return false;
        }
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
            if (StrUtil.isNotEmpty(preFrameRemainingData)) {
                // 与上一遥测帧剩余数据拼接
                this.allPackageData = preFrameRemainingData + this.decryptedData;
                return;
            }
        }
        /* 如果不连续或上一帧遗留数据不是遥测包主导头，则截取掉主导头指针前数据 */
        this.allPackageData = this.decryptedData;
        this.packageDataSearchIndex = HexUtil.toIntDec(this.packageHeaderIndex, RadixEnum.BIN) << 3;// 当前帧起始包index
    }

    /**
     * 遥测帧数据拆分为遥测包
     */
    public void unzipFrame() throws Exception {
        this.packageSearchResult = new SuSatTypeTelemetryPackage.PackageSearchResult();
        this.packageSearchResult.setSatellite(satellite);
        this.packageSearchResult.setSatelliteId(satelliteId);
        this.packageSearchResult.setParseConfig(parseConfig);

        /* 将固定遥测区数据转为固定遥测包 */
        this.packageSearchResult.setFixedPackage(this.getFixedTelemetryPackage());

        /* 解析搜索遥测帧数据域 */
        SuSatTypeTelemetryPackage.searchAll(
                this.packageSearchResult,
                this.satellite, this.parseConfig, this.preFrame, this.isValid, this.allPackageData,
                this.packageDataSearchIndex);

        /* 设置遗留数据 */
        this.leftData = this.packageSearchResult.getLeftData();

        /* 输出拆出的遥测包 */
        this.packageSearchResult.printPackages();
    }

    /**
     * 获取实时固定遥测包
     */
    private SuSatTypeTelemetryPackage getFixedTelemetryPackage() {
        /* 获取对应星固定遥测包的包代号 */
        return new SuSatTypeTelemetryPackage(this.satellite,
                this.parseConfig.getTelemetryPlanId(), this.parseConfig.getFrameInsertTime(),
                CacheService.getBPackage(satelliteId, "00110000"),
                false, this.isValid, true, this.fixedPackageData);
    }

    /**
     * 遥测包解析
     */
    @Override
    public HealthCheckMessageBO unpackPackages() {
        /* 定义存储实遥和延遥数据List */
        List<BPackageData> packageDataList = Collections.synchronizedList(new ArrayList<>());
        List<BPackageData> delayedPackageDataList = Collections.synchronizedList(new ArrayList<>());
        /* 遥测包解析 */
        List<SuSatTypeTelemetryPackage> packages = this.packageSearchResult.getHandlePackages();
        CountDownLatch countDownLatch = new CountDownLatch(packages.size());
        packages.forEach(pkg -> {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    BPackageData unpackedData = pkg.unpack();
                    /* 空包直接丢了 */
                    if (ObjectUtil.isNotNull(unpackedData)) {
                        if (pkg.getDelay()) {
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
        this.satelliteTime = CacheService.getSatelliteTime(satelliteId, false);
        LocalDateTime frameInsertTime = this.getParseConfig().getFrameInsertTime();

        /* 生产BFrameData */
        BFrameData frameData = new BFrameData();
        frameData.setFrameData(this.frame);
        frameData.setDelayFlag(0);
        frameData.setSatelliteTime(this.satelliteTime);
        frameData.setInsertTime(frameInsertTime);
        frameData.setSatelliteId(this.satelliteId);
        frameData.setValidFlag(isValid);
        frameData.setTaskId(parseConfig.getTelemetryPlanId());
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
}
