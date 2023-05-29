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
    private List<BParam> params;                // 遥测包对应的遥测参数

    public SuSatTypeTelemetryPackage(BSatellite satellite, TelemetryParseConfig parseConfig,
                                     BPackage pkg, Boolean delay, Boolean valid,
                                     String data) {
        this.satellite = satellite;
        this.parseConfig = parseConfig;
        this.pkg = pkg;
        this.params = TelemetryCacheUtil.getPkgBParams(pkg.getId());
        this.delay = delay;
        this.valid = valid;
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
                                                Integer searchIndex)
            throws Exception {
        PackageSearchResult packageSearchResult = new PackageSearchResult();
        packageSearchResult.setSatellite(satellite);
        packageSearchResult.setSatelliteId(satellite.getId());
        packageSearchResult.setParseConfig(parseConfig);


        Long satelliteId = satellite.getId();
        int searchDataLen = searchData.length();
        Matcher pkgMatcher = TelemetryCacheUtil.getPkgMatcher(satelliteId).matcher(searchData);
        int pkcCount = -1; // 用于判断是否上帧遗留包
        while (pkgMatcher.find(searchIndex)) {
            pkcCount++;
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

            /* 判断是否跳过延遥包 */
            if (parseConfig.getSkipDelayedPackage() && delay) {
                continue;
            }

            /* 获取包数据域 */
            String data = searchData.substring(dataStart, dataEnd);
            SuSatTypeTelemetryPackage suSatTypeTelemetryPackage = new SuSatTypeTelemetryPackage(satellite, parseConfig, pkg, delay, frameValid, data);

            /* 判断是否上一遥测帧遗留包,只有处理第一个遥测包时判断 */
            if (pkcCount == 0 && ObjectUtil.isNotNull(preFrame)) {
                String preFrameLeftData = preFrame.getLeftData();
                if (StrUtil.isNotBlank(preFrameLeftData)) {
                    /* 设置遗留包解析配置为上一帧解析配置 */
                    suSatTypeTelemetryPackage.setParseConfig(preFrame.getParseConfig());
                    packageSearchResult.setLeftPackage(suSatTypeTelemetryPackage);
                }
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
    public BPackageData unpack() {
        /* 判断遥测包内是否存在遥测参数 */
        List<BParam> bParams = this.getParams();
        if (CollectionUtil.isEmpty(bParams)) {
            log.error("{},无此类型包（{}）参数", this.satellite.getCnName(), this.pkg.getPkgCode());
            return null;
        }

        /*  包数据组装 */
        BPackageData pkgData = new BPackageData();
        pkgData.setPackageData(this.data);
        pkgData.setDelayFlag(this.delay);
        pkgData.setValidFlag(this.valid);
        pkgData.setBPackage(this.pkg);
        pkgData.setPackageId(this.pkg.getId());
        pkgData.setSatelliteId(this.satellite.getId());
        pkgData.setTaskId(this.parseConfig.getTelemetryPlanId());
        pkgData.setInsertTime(this.insertTime);
        pkgData.setSatelliteTime(this.satelliteTime);

        /* 判断是否需要进行参数解析 */
        if (!parseConfig.getParseParam()) {
            // 无需进行参数解析直接返回
            return pkgData;
        }

        /* 遥测包各参数解析 */
        pkgData.setParamDataList(unpack(params));
        return pkgData;
    }

    /**
     * 遥测帧拆参
     *
     * @param params 需要解析的遥测参数
     */
    public List<BParamData> unpack(List<BParam> params) {
        final Long satelliteId = this.satellite.getId();
        final int bParamsNum = params.size();
        final CountDownLatch latch = new CountDownLatch(bParamsNum);
        List<BParamData> paramDataList = Collections.synchronizedList(new ArrayList<>());
        SaveDataSource saveDataSource = SaveDataSource.TD_ENGINE;

        /* 遥测参数解析配置 */
        ProtocolParam.ParamDataConfig paramDataConfig = new ProtocolParam.ParamDataConfig(
                this.delay, this.satelliteTime, this.parseConfig, saveDataSource);

        for (int i = 0; i < bParamsNum; i++) {
            int finalI = i;
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                BParam param = params.get(finalI);
                try {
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
        return paramDataList;
    }

    /**
     * 从固定遥测包提取星时
     */
    public LocalDateTime extractSatelliteTime() throws Exception {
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

        /* 计算当前星时 */
        LocalDateTime satelliteTime = baseTime
                .plusSeconds(Long.parseLong(second, 16))
                .plusNanos(Long.parseLong(millisecond, 16) * 1000000);

        /* 将解析出的星时置入缓存 */
        TelemetryCacheUtil.cacheSatelliteTime(satelliteId, this.delay, satelliteTime);
        return satelliteTime;
    }

    @Data
    public static class PackageSearchResult {
        /**
         * 卫星对象
         */
        private BSatellite satellite;
        /**
         * 卫星id
         */
        private Long satelliteId;
        /**
         * 遥测解析配置
         */
        private TelemetryParseConfig parseConfig;
        /**
         * 上一帧遗留遥测包
         */
        private SuSatTypeTelemetryPackage leftPackage;
        /**
         * 实时固定遥测包
         */
        private SuSatTypeTelemetryPackage fixedPackage;
        /**
         * 延遥固定遥测包
         */
        private List<SuSatTypeTelemetryPackage> delayedFixedPackages = new ArrayList<>();
        /**
         * 遥测帧数据域中的遥测包（除去延遥固定遥测包、与上一帧遗留包）
         */
        private List<SuSatTypeTelemetryPackage> normalPackages = new ArrayList<>();
        /**
         * 上一帧遗留数据
         */
        private String leftData;

        /**
         * 需要拆参的遥测包
         */
        private List<SuSatTypeTelemetryPackage> handlePackages = new ArrayList<>();

        public void setSatellite(BSatellite satellite) {
            this.satellite = satellite;
            this.satelliteId = satellite.getId();
        }

        public void setFixedPackage(SuSatTypeTelemetryPackage fixedPackage) throws Exception {
            /* 提取星时 */
            LocalDateTime satelliteTime = fixedPackage.extractSatelliteTime();
            /* 设置插入时间*/
            LocalDateTime frameInsertTime = fixedPackage.getParseConfig().getFrameInsertTime();
            /* 设置包时间配置配置 */
            fixedPackage.setParseTimeConfig(satelliteTime, frameInsertTime);
            /* 设置包对象 */
            this.fixedPackage = fixedPackage;
            this.handlePackages.add(fixedPackage);
        }

        public void setLeftPackage(SuSatTypeTelemetryPackage leftPackage) {
            /* 设置遗留包星时为上一帧星时 */
            Boolean delay = leftPackage.getDelay();
            LocalDateTime satelliteTime = TelemetryCacheUtil.getSatelliteTime(this.satelliteId, delay);
            /* 设置遗留包插入时间为上一帧插入时间 */
            LocalDateTime frameInsertTime = leftPackage.getParseConfig().getFrameInsertTime();
            /* 设置包时间配置配置 */
            leftPackage.setParseTimeConfig(satelliteTime, frameInsertTime);
            /* 设置包对象 */
            this.leftPackage = leftPackage;
            this.handlePackages.add(leftPackage);
        }

        public void addDelayedFixedPackage(SuSatTypeTelemetryPackage pkg) throws Exception {
            /* 提取星时 */
            LocalDateTime satelliteTime = pkg.extractSatelliteTime();
            /* 设置插入时间*/
            LocalDateTime frameInsertTime = pkg.getParseConfig().getFrameInsertTime();
            /* 设置包时间配置配置 */
            pkg.setParseTimeConfig(satelliteTime, frameInsertTime);
            /* 设置包对象 */
            this.delayedFixedPackages.add(pkg);
            this.handlePackages.add(pkg);
        }

        public void addPackages(SuSatTypeTelemetryPackage pkg) {
            /* 获取星时 */
            Boolean delay = pkg.getDelay();
            LocalDateTime satelliteTime = TelemetryCacheUtil.getSatelliteTime(this.satelliteId, delay);
            if (delay && satelliteTime == null) {
                log.error("{},当前暂无delayedSatelliteTime，当前遥测帧延时遥测包{}已被丢弃！", this.satellite.getCnName(), pkg.getPkg().getPkgDesc());
                return;
            }

            /* 设置插入时间*/
            LocalDateTime frameInsertTime = pkg.getParseConfig().getFrameInsertTime();
            /* 设置包时间配置配置 */
            pkg.setParseTimeConfig(satelliteTime, frameInsertTime);
            /* 设置包对象 */
            this.normalPackages.add(pkg);
            this.handlePackages.add(pkg);
        }

        public void printPackages() {
            List<String> pkgDescList = handlePackages.stream()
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
