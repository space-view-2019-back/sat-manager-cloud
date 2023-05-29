package com.ht.cloud.bo.pkg;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.RadixEnum;
import com.ht.cloud.enums.SaveDataSource;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.utils.TelemetryCacheUtil;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 苏丹一号遥测包对象
 * @author: JiachengLai
 * @create: 2021-01-08
 **/

@Getter
@Setter
@Slf4j
public class SuSatTypeTelemetryPackage extends BaseTelemetryPackage {
    private String packageData;                 // 遥测包数据(Bin，包主导头+包数据域)

    /* 包数据域 */
    private String data;                        // 包数据域(Bin)

    /* 自定义参数 */
    private Boolean delay;                      // 是否是延遥,true-延时 false-实时
    private Boolean valid;                      // 正确性标识,true-正确包 false-错误包
    private BPackage pkg;                       // 对应的遥测包

    List<BParam> params = new ArrayList<>();    // 遥测数据包中的参数表

    private LocalDateTime satelliteTime;
    private LocalDateTime insertTime;

    public SuSatTypeTelemetryPackage(BSatellite satellite, TelemetryParseConfig parseConfig,
                                     BPackage pkg, Boolean delay, Boolean valid,
                                     String packageData, String data) {
        this.satellite = satellite;
        this.parseConfig = parseConfig;
        this.pkg = pkg;
        this.delay = delay;
        this.valid = valid;
        this.packageData = packageData;
        this.data = data;
    }

    /**
     * 初始化遥测包解析时间配置
     */
    public void setParseTimeConfig(LocalDateTime satelliteTime, LocalDateTime insertTime) {
        this.setSatelliteTime(satelliteTime);
        this.setInsertTime(insertTime);
    }

    /**
     * 判断是否固定遥测包
     * 固定遥测包包标识固定为0x30
     */
    public Boolean isFixedPackage() {
        return "30".equals(this.pkg.getPkgFlag());
    }

    public static PackageSearchResult searchAll(BSatellite satellite, TelemetryParseConfig parseConfig,
                                                SuSatTypeTelemetryFrame preFrame,
                                                Boolean frameValid, String searchData,
                                                Integer searchIndex) {
        Long satelliteId = satellite.getId();
        PackageSearchResult packageSearchResult = new PackageSearchResult();
        int searchDataLen = searchData.length();
        Matcher pkgMatcher = TelemetryCacheUtil.getPkgMatcher(satelliteId).matcher(searchData);
        boolean checkLeftPkg = true; // 用于判断是否上帧遗留包
        while (pkgMatcher.find(searchIndex)) {
            /* 获取遥测包类型 */
            String packageType = pkgMatcher.group(2);
            BPackage pkg = TelemetryCacheUtil.getPackage(satelliteId, packageType);

            /* 校验数据（通过校验包长） */
            int start = pkgMatcher.start();
            int pkgLenStart = start + 32;
            int pkgLenEnd = start + 48;
            if (pkgLenEnd > searchDataLen) {
                // 遥测包数据不完整，有部分数据在下一遥测帧
                break;
            }
            String pkgLenBin = searchData.substring(pkgLenStart, pkgLenEnd);
            Integer pkgLen = HexUtil.toIntDec(pkgLenBin, RadixEnum.BIN);
            if (!pkgLen.equals(pkg.getPkgLen())) {
                // 若包长对不上则视为错误数据，搜索时跳过此数据
                searchIndex += 18;
                continue;
            }

            /* 获取延遥标识 */
            boolean delay = "1".equals(pkgMatcher.group(1));

            /* 设置下次搜索起始位置 */
            int dataStart = start + 48;
            int dataEnd = dataStart + ((pkgLen + 1) << 3);
            if (dataEnd > searchDataLen) {
                // 遥测包数据不完整，有部分数据在下一遥测帧
                break;
            }
            searchIndex = dataEnd;

            /* 获取包数据域 */
            String data = searchData.substring(dataStart, dataEnd);

            SuSatTypeTelemetryPackage suSatTypeTelemetryPackage = new SuSatTypeTelemetryPackage(satellite, parseConfig, pkg, delay, frameValid, data, data);

            /* 判断是否上一遥测帧遗留包 */
            if (checkLeftPkg && ObjectUtil.isNotNull(preFrame)) {
                String preFrameLeftData = preFrame.getLeftData();
                if (StrUtil.isNotBlank(preFrameLeftData)) {
                    packageSearchResult.setLeftPackage(suSatTypeTelemetryPackage);
                }
            } else {
                /* 只有处理第一个遥测包时判断 */
                checkLeftPkg = false;
            }

            /* 判断是否为延时固定遥测包 */
            if (suSatTypeTelemetryPackage.isFixedPackage()) {
                packageSearchResult.addDelayedFixedPackage(suSatTypeTelemetryPackage);
            }

            packageSearchResult.addPackages(suSatTypeTelemetryPackage);
        }

        /* 设置遗留遥测包数据 */
        if (searchIndex != searchDataLen) {
            packageSearchResult.setLeftData(searchData.substring(searchIndex));
        }

        packageSearchResult.setSatellite(satellite);
        return packageSearchResult;
    }

    @Override
    public BPackageData unpack(LocalDateTime paramInsertTime) {
        /* 根据遥测数据包类型获取相应的遥测数据包内参数表 */
        long satelliteId = this.satellite.getId();

        List<BParam> params = ServiceUtil.getCustomRedisService().getPkgParams(satelliteId, this.pkg.getPkgCode());
        if (CollectionUtil.isEmpty(params)) {
            log.error("{},无此类型包（{}）参数", this.satellite.getCnName(), this.pkg.getPkgCode());
            return null;
        }

        /* 如果是固定遥测包，且所解析参数为星时，则将最新星时放到Redis中备用 */
        if (this.isFixedPackage()) {
            try {
                getSatelliteTime();
            } catch (Exception e) {
                log.error(String.format("[%s]获取星时失败！", this.satellite.getCnName()), e);
                return null;
            }
        }

        /* 获取当时星时 */
        LocalDateTime satelliteTime = TelemetryCacheUtil.getSatelliteTime(satelliteId, this.delay);

        if (satelliteTime == null) { // 若项目刚启动可能存在暂无延时遥测星时问题
            log.error("{},当前暂无delayedSatelliteTime，当前遥测帧延时遥测包已被丢弃！", this.satellite.getCnName());
            return null;
        }

        /*  包数据组装 */
        BPackageData pkgData = new BPackageData();
        pkgData.setPackageData(data);
        pkgData.setDelayFlag(delay);
        pkgData.setPackageId(pkg.getId());
        pkgData.setBPackage(pkg);
        pkgData.setSatelliteId(satelliteId);
        pkgData.setTaskId(parseConfig.getTelemetryPlanId());
        pkgData.setInsertTime(paramInsertTime);
        pkgData.setValidFlag(this.valid);
        pkgData.setSatelliteTime(satelliteTime);

        /* 需要解析参数时，再进行解析 */
        if (parseConfig.getParseParam()) {
            /* 遥测包各参数解析 */
            int bParamListLength = params.size();
            List<BParamData> paramDataList = Collections.synchronizedList(new ArrayList<>());
            final CountDownLatch latch = new CountDownLatch(bParamListLength);
            SaveDataSource saveDataSource = SaveDataSource.TD_ENGINE;
            for (int i = 0; i < bParamListLength; i++) {
                int finalI = i;
                CachedThreadPoolSingleton.getInstance().execute(() -> {
                    BParam param = params.get(finalI);
                    if (param.getBitStart() == null) {
                        log.info(String.format("%s中参数%s配置错误-->bitStart为空，已忽略！", this.satellite.getCnName(), param.getParaCode()));
                        latch.countDown();
                    }

                    try {
                        ProtocolParam.ParamDataConfig paramDataConfig = new ProtocolParam.ParamDataConfig(
                                this.delay, satelliteTime, parseConfig, saveDataSource);

                        BParamData paramData = ProtocolParam.make(this.satellite, param,
                                        ProtocolParam.DataTypeEnum.PACKAGE_DATA, this.data,
                                        paramDataConfig)
                                .unpack();
                        if (ObjectUtil.isNotNull(paramData)) {
                            if (!this.delay) {
                                // 仅缓存实遥数据
                                TelemetryCacheUtil.cacheParamData(satelliteId, param.getId(), paramData);
                            }
                            paramDataList.add(paramData);
                        }
                    } catch (Exception e) {
                        log.error(String.format("%s中参数%s解析异常", this.satellite.getCnName(), param.getParaCode()), e);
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

    public void getSatelliteTime() throws Exception {
        /* 获取星时配置 */
        Long satelliteId = satellite.getId();
        String satelliteTimeCode = (String) satellite.getTelemetryParseConfig("星时参数代号", String.class);
        String satelliteTimeMillisecondCode = (String) satellite.getTelemetryParseConfig("星时毫秒值参数代号", String.class);
        LocalDateTime baseTime = (LocalDateTime) satellite.getTelemetryParseConfig("星时基准时间", LocalDateTime.class);

        /* 获取星时参数解析规则 */
        BParam secondParam = ServiceUtil.getCustomRedisService().getBParam(satelliteId, satelliteTimeCode);
        String second = ProtocolParam.extractRawValue(this.data, secondParam);
        BParam millisecondParam = ServiceUtil.getCustomRedisService().getBParam(satelliteId, satelliteTimeMillisecondCode);
        String millisecond = ProtocolParam.extractRawValue(this.data, millisecondParam);
        /* 获取当前星时 */
        LocalDateTime satelliteTime = baseTime
                .plusSeconds(Long.parseLong(second, 16))
                .plusNanos(Long.parseLong(millisecond, 16) * 1000000);
        /* 将星时放入缓存 */
        TelemetryCacheUtil.cacheSatelliteTime(satelliteId, this.delay, satelliteTime);
    }

    @Data
    public static class PackageSearchResult {
        private BSatellite satellite;
        private SuSatTypeTelemetryPackage leftPackage;
        private SuSatTypeTelemetryPackage fixedPackage;
        private List<SuSatTypeTelemetryPackage> delayedFixedPackages = new ArrayList<>();
        private List<SuSatTypeTelemetryPackage> packages = new ArrayList<>();
        private String leftData;

        public void addDelayedFixedPackage(SuSatTypeTelemetryPackage pkg) {
            this.delayedFixedPackages.add(pkg);
        }

        public void addPackages(SuSatTypeTelemetryPackage pkg) {
            this.packages.add(pkg);
        }

        public void printPackages() {
            List<SuSatTypeTelemetryPackage> outputPackages = new ArrayList<>();
            if (ObjectUtil.isNotNull(this.leftPackage)) {
                outputPackages.add(this.leftPackage);
            }
            outputPackages.add(this.fixedPackage);
            outputPackages.addAll(this.delayedFixedPackages);
            outputPackages.addAll(this.packages);
            List<String> pkgDescList = outputPackages.stream()
                    .map(e -> (e.getDelay() ? "延时" : "实时") + e.getPkg().getPkgDesc())
                    .collect(Collectors.toList());
            log.info("卫星[{}]拆包成功，共拆出[{}]个包：{}", this.satellite.getCnName(), pkgDescList.size(), pkgDescList);
        }

        public void setLeftData(String leftData) {
            if (Pattern.matches("^(10101010)+$", leftData)) {
                return;
            }
            this.leftData = leftData;
        }
    }
}
