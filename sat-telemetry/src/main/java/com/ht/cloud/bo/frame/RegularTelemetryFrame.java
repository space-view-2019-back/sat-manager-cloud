package com.ht.cloud.bo.frame;

/**
 * @program: sat-manager-cloud
 * @description: 苏丹一号类型的遥测帧
 * @author: JiachengLai
 * @create: 2021-03-16
 **/

import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.bo.pkg.RegularTelemetryPackage;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.RadixEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.impl.CacheService;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.FrameUnpackResult;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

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
public class RegularTelemetryFrame extends BaseTelemetryFrame {
    /* 遥测帧内容 */
    private String header;                                          // 帧同步头,帧头(hex)
    private String identificationCode;                              // 卫星识别码(hex)
    private String fixedPackageData;                                // 固定遥测区(hex)
    private String frameCountHex;                                   // 帧计数(hex)
    private String packageHeaderIndex;                              // 主导头指针(从0开始)，hex
    private String encryptedData;                                   // 帧数据域(加扰)，hex
    private String decryptedData;                                   // 帧数据域(未加扰)，hex
    private String allPackageData;                                  // 将要被处理的数据("截取掉无用数据的数据"或与"上一遥测帧剩余数据拼接后的数据"，未加扰)，hex

    private String checkSum;                                        // 差错控制域，hex

    private RegularTelemetryFrame preFrame;                         // 前一连续遥测帧

    private Integer packageDataSearchIndex = 0;

    private BSatellite.RegularFrameParseConfig frameParseConfig;    // 解析配置

    private RegularTelemetryPackage.PackageSearchResult packageSearchResult; // 遥测帧包查询结果

    public RegularTelemetryFrame(BSatellite satellite, TelemetryParseConfig parseConfig, String frameHex) {
        super(satellite, parseConfig, frameHex);
        this.frameParseConfig = satellite.getRegularFrameParseConfig();
    }

    @Override
    public FrameUnpackResult unpack() throws Exception {
        final TimeInterval timer = new TimeInterval(true);
        timer.start("遥测解析计时");

        /* 提取数据 */
        timer.start("遥测帧提取");
        this.extract();
        log.info(String.format("遥测帧提取:%s ms", DateUtil.nano2ms(timer.interval("遥测帧提取"))));

        /* 数据解密及校验 */
        timer.start("遥测帧解密&CRC计算");
        this.valid = this.decryptAndVerify();
        if (!this.valid) {
            // 校验不通过，抛弃
            return null;
        }
        log.info(String.format("遥测帧解密&CRC计算:%s ms", DateUtil.nano2ms(timer.interval("遥测帧解密&CRC计算"))));

        /* 判断遥测帧连续性，并进行相应操作 */
        this.verifyContinuity();

        /* 进行遥测帧拆包 */
        timer.start("遥测帧拆包");
        this.packageSearchResult = this.unzipFrame();
        log.info(String.format("遥测帧拆包:%s ms", DateUtil.nano2ms(timer.interval("遥测帧拆包"))));

        /* 遥测包解析 */
        timer.start("遥测包解析");
        super.setSatelliteTime(this.packageSearchResult.getFixedPackage().getSatelliteTime());
        FrameUnpackResult frameUnpackResult = this.unpackPackages();
        log.info(String.format("遥测包解析:%s ms", DateUtil.nano2ms(timer.interval("遥测包解析"))));

        /* 生产BFrameData */
        frameUnpackResult.setFrameData(super.makeBFrameData());

        /* 缓存当前帧到Redis，作为下一帧遥测帧的上一帧遥测帧信息 */
        CacheService.cacheRegularTelemetryFrame(this);

        /* 生产自定义包数据（全为实时遥测） */
        if (this.parseConfig.getParseCustomizedParam()) {
            // timer.start("自定义参数解析计时");
            // frameUnpackResult.getPackageDataList()
            //         .addAll(this.produceCustomizedParamDatas(this.satelliteTime, this.insertTime, this.taskId));
            // log.info(String.format("生产自定义参数:%s ms", DateUtil.nano2ms(timer.interval("自定义参数解析计时"))));
        }

        /* 日志输出 */
        log.info("遥测帧解析耗时:{} ms", DateUtil.nano2ms(timer.interval("遥测解析计时")));
        return frameUnpackResult;
    }

    public void extract() {
        Matcher matcher = CacheService.getFramePattern(this.satelliteId).matcher(frame);
        if (!matcher.find()) {
            throw new RuntimeException("传入数据中不存在遥测帧信息");
        }
        this.frame = matcher.group(0);
        this.header = matcher.group(1);
        this.identificationCode = matcher.group(2);
        this.fixedPackageData = matcher.group(3);
        this.frameCountHex = matcher.group(4);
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
        /* RegularTelemetry解密方法为双字节异或，异或字均为09D7 */
        this.decryptedData = CalculateUtil.xorFor09D7(this.encryptedData);
    }

    public boolean verifyCheckSum() {
        return this.checkSum.equals(CalculateUtil.calcCheckSumForHex(this.produceCheckSumCalcData()));
    }

    public String produceCheckSumCalcData() {
        String data;
        switch (this.frameParseConfig.getCheckSumDataType()) {
            case "decryptedData":
                data = this.decryptedData;
                break;
            case "encryptedData":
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
                this.frameCountHex,
                this.packageHeaderIndex,
                data);
    }

    public Boolean checkContinuous() {
        this.frameCount = HexUtil.toIntDec(this.frameCountHex, RadixEnum.HEX);
        /* 获取上一帧数据 */
        this.preFrame = CacheService.getRegularTelemetryFrame(this.satelliteId);
        if (this.preFrame == null) {
            return false;
        }
        /* 计算帧计数循环最大值 */
        int circleNum = 2 << (this.frameCountHex.length() - 1);
        /* 判断遥测帧是否连续 */
        if (CalculateUtil.circleAdd(this.preFrame.getFrameCount(), 1, circleNum) == this.frameCount) {
            return true;
        }
        this.preFrame = null;
        return false;
    }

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
        this.packageDataSearchIndex = HexUtil.toIntDec(this.packageHeaderIndex, RadixEnum.HEX) << 1;// 当前帧起始包index
    }

    /**
     * 遥测帧数据拆分为遥测包
     */
    public RegularTelemetryPackage.PackageSearchResult unzipFrame() throws Exception {
        RegularTelemetryPackage.PackageSearchResult packageSearchResult = new RegularTelemetryPackage.PackageSearchResult();
        packageSearchResult.setSatellite(satellite);
        packageSearchResult.setSatelliteId(satelliteId);
        packageSearchResult.setParseConfig(parseConfig);

        /* 将固定遥测区数据转为固定遥测包 */
        packageSearchResult.setFixedPackage(this.getFixedTelemetryPackage());

        /* 解析搜索遥测帧数据域 */
        RegularTelemetryPackage.searchAll(
                packageSearchResult,
                this.satellite, this.parseConfig, this.preFrame, this.valid, this.allPackageData,
                this.packageDataSearchIndex);

        /* 设置遗留数据 */
        this.leftData = packageSearchResult.getLeftData();

        /* 输出拆出的遥测包 */
        packageSearchResult.printPackages();
        return packageSearchResult;
    }

    /**
     * 获取实时固定遥测包
     */
    private RegularTelemetryPackage getFixedTelemetryPackage() {
        /* 获取对应星固定遥测包的包代号 */
        return new RegularTelemetryPackage(
                this.satellite, this.taskId,
                this.insertTime, CacheService.getBPackage(satelliteId, "30"),
                DelayFlagEnum.REALTIME, this.valid, true, this.fixedPackageData);
    }

    /**
     * 遥测包解析
     *
     * @return
     */
    public FrameUnpackResult unpackPackages() {
        /* 定义存储实遥和延遥数据List */
        List<BPackageData> packageDataList = Collections.synchronizedList(new ArrayList<>(20));
        List<BPackageData> delayedPackageDataList = Collections.synchronizedList(new ArrayList<>());
        /* 遥测包解析 */
        List<RegularTelemetryPackage> packages = this.packageSearchResult.getHandlePackages();
        CountDownLatch countDownLatch = new CountDownLatch(packages.size());
        packages.forEach(pkg ->
                CachedThreadPoolSingleton.getInstance().execute(() -> {
                    try {
                        BPackageData unpackedData = pkg.unpack();
                        /* 空包直接丢了 */
                        if (unpackedData == null) {
                            return;
                        }
                        /* 区分实遥延遥包 */
                        if (pkg.getDelayFlag() == DelayFlagEnum.DELAYED) {
                            delayedPackageDataList.add(unpackedData);
                        } else {
                            packageDataList.add(unpackedData);
                        }
                    } catch (Exception e) {
                        log.error("遥测包解析失败！", e);
                    } finally {
                        countDownLatch.countDown();
                    }
                }));
        ThreadUtil.safeAwait(countDownLatch);
        return new FrameUnpackResult(packageDataList, delayedPackageDataList);
    }
}
