package com.ht.cloud.bo.frame;

/**
 * @program: sat-manager-cloud
 * @description: 微厘类型的遥测帧
 * @author: JiachengLai
 * @create: 2022-08-25
 **/

import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.date.TimeInterval;
import com.ht.cloud.bo.pkg.RegularTelemetryPackage;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.service.impl.CacheService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.vo.FrameUnpackResult;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;

/**
 * 微厘类型的遥测帧 使用此类处理，格式如下：
 * 传输过来的直接就是“平台遥测包”中的“平台遥测信息n”，这里将“平台遥测信息n”作为遥测帧处理
 */
@Slf4j
@Getter
@Setter
public class AlnesTypeTelemetryFrame extends BaseTelemetryFrame {
    private BSatellite.ALNESFrameParseConfig frameParseConfig;      // 解析配置
    private RegularTelemetryPackage regularTelemetryPackage;        // 遥测帧解析出的遥测包

    public AlnesTypeTelemetryFrame(BSatellite satellite, TelemetryParseConfig parseConfig, String frameHex) {
        super(satellite, parseConfig, frameHex);
        this.frameParseConfig = satellite.getAlnesFrameParseConfig();
    }

    @Override
    public FrameUnpackResult unpack() throws Exception {
        final TimeInterval timer = new TimeInterval();
        timer.start("遥测解析计时");

        /* 提取遥测包 */
        this.regularTelemetryPackage = extractPackages();

        /* 输出提取出的遥测包 */
        this.printPackage();

        /* 遥测包解析 */
        timer.start("遥测包解析计时");
        FrameUnpackResult frameUnpackResult = this.unpackPackages();
        log.info(String.format("遥测包解析:%s ms", timer.intervalMs("遥测包解析计时")));

        /* 生产BFrameData */
        super.setSatelliteTime(frameUnpackResult.getAllDataList().get(0).getSatelliteTime());
        frameUnpackResult.setFrameData(super.makeBFrameData());

        /* 日志输出 */
        log.info("遥测帧解析耗时:{}ms", timer.intervalMs("遥测解析计时"));
        return frameUnpackResult;
    }

    /**
     * 从帧数据域里提取遥测包
     * 信息类型(2B)+信息长度(2B)+信息时间(6B)+平台遥测参数组（n，取决于信息长度）
     */
    public RegularTelemetryPackage extractPackages() {
        /* 数据提取 */
        String pkgCode = this.frame.substring(0, 4);
        String pkgLen = this.frame.substring(4, 8);
        String pkgData = this.frame.substring(20);

        /* 校验数据正确性 */
        BPackage pkg = CacheService.getBPackage(satellite.getId(), pkgCode);
        if (!validate(pkg, pkgCode, pkgLen, pkgData)) {
            return null;
        }

        /* 星时解析 */
        String satelliteTimeInfo = this.frame.substring(8, 20);
        this.satelliteTime = parseSatelliteTime(this.satellite, satelliteTimeInfo);
        // 星时校验
        if (this.satelliteTime.isAfter(this.insertTime.plusDays(1))) {
            log.error("卫星[{}]星时错误{},已丢弃！", this.satelliteCnName, DateUtil.formatAccurately(satelliteTime));
            return null;
        }
        // 设定延遥标识
        this.delayFlag = DelayFlagEnum.getEnum(LocalDateTimeUtil.between(this.satelliteTime, this.insertTime, ChronoUnit.SECONDS) > 180);
        // 星时防止重复
        LocalDateTime cachedSatelliteTime = CacheService.getSatelliteTime(satellite.getId(), this.delayFlag);
        if (cachedSatelliteTime != null) {
            if (this.satelliteTime.getMinute() == cachedSatelliteTime.getMinute()
                    && this.satelliteTime.getSecond() == cachedSatelliteTime.getSecond()) {
                // 星时相同则累加1ms
                this.satelliteTime = this.satelliteTime.plusNanos(1000000);
            }
        }
        // 将星时放入缓存
        CacheService.cacheSatelliteTime(satellite.getId(), this.delayFlag, this.satelliteTime);

        // 构造遥测包
        RegularTelemetryPackage telemetryPackage = new RegularTelemetryPackage(
                this.satellite,
                this.taskId, this.insertTime,
                pkg, this.delayFlag, true, this.parseConfig.getParseParam(),
                pkgData);

        telemetryPackage.setSatelliteTime(this.satelliteTime);
        return telemetryPackage;
    }

    /**
     * 校验遥测包是否正确
     */
    public boolean validate(BPackage pkg, String pkgCode, String pkgLen, String pkgData) {
        // 校验包类型
        if (pkg == null) {
            log.error("{}包类型({})不存在！", satellite.getCnName(), pkgCode);
            return false;
        }
        // 校验包长度
        int len = HexUtil.hexToInt(pkgLen); // 信息类型+信息长度+信息时间=80b
        Integer rightPkgLen = pkg.getPkgLen();
        if (!rightPkgLen.equals(len)) {
            log.error("{}包类型({})包长度与数据库配置不一致，当前包长度[{}]，数据库配置包长度[{}]！", satellite.getCnName(), pkg.getPkgDesc(), len, rightPkgLen);
            return false;
        }
        // 校验数据长度
        int pkgDataHexLen = rightPkgLen << 1;
        int dataBinLen = pkgData.length() + 20; // 信息类型+信息长度+信息时间=80b，信息长度包含（信息类型+信息长度+信息时间+信息内容）
        if (dataBinLen != pkgDataHexLen) {
            log.error("{}包类型({})数据长度[{}]与包长度[{}]不一致！", this.satellite.getCnName(), pkg.getPkgDesc(), dataBinLen, pkgDataHexLen);
            return false;
        }
        return true;
    }

    /**
     * 将信息时间hex转为星时
     *
     * @param satelliteInfo 时间信息（hex）
     */
    public LocalDateTime parseSatelliteTime(BSatellite satellite, String satelliteInfo) {
        BSatellite.ALNESFrameParseConfig parseConfig = satellite.getAlnesFrameParseConfig();
        LocalDateTime baseTime = parseConfig.getSatelliteTimeBaseTime();
        Matcher matcher = RegexUtil.getMatcher(parseConfig.getSatelliteInfoBinRegex(), HexUtil.hex2Bin(satelliteInfo));
        matcher.find();
        Long week = HexUtil.bin2Long(matcher.group("week"));
        Long second = HexUtil.bin2Long(matcher.group("second"));
        Long millionSecond = HexUtil.bin2Long(matcher.group("millisecond"));
        return baseTime.plusWeeks(week)
                .plusSeconds(second)
                .plusNanos(millionSecond * 1000000);
    }

    public void printPackage() {
        log.info("卫星[{}]拆包成功，共拆出[{}]个包：{}", this.satelliteCnName, 1,
                (this.regularTelemetryPackage.getDelayFlag() == DelayFlagEnum.DELAYED ? "延时" : "实时") + this.regularTelemetryPackage.getPkg().getPkgDesc());
    }

    /**
     * 遥测包解析
     *
     * @return
     */
    @Override
    public FrameUnpackResult unpackPackages() {
        /* 定义存储实遥和延遥数据List */
        List<BPackageData> packageDataList = Collections.synchronizedList(new ArrayList<>());
        List<BPackageData> delayedPackageDataList = Collections.synchronizedList(new ArrayList<>());
        /* 遥测包解析 */
        try {
            BPackageData unpackedData = this.regularTelemetryPackage.unpack();
            /* 空包直接丢了 */
            if (unpackedData != null) {
                /* 区分实遥延遥包 */
                if (this.regularTelemetryPackage.getDelayFlag() == DelayFlagEnum.DELAYED) {
                    delayedPackageDataList.add(unpackedData);
                } else {
                    packageDataList.add(unpackedData);
                }
            }
        } catch (Exception e) {
            log.error("遥测包解析失败！", e);
        }
        return new FrameUnpackResult(packageDataList, delayedPackageDataList);
    }
}
