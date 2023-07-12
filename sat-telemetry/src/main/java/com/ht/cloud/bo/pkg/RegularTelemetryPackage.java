package com.ht.cloud.bo.pkg;

import com.ht.cloud.bo.frame.RegularTelemetryFrame;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.RadixEnum;
import com.ht.cloud.enums.SaveDataSource;
import com.ht.cloud.factory.IOBoundThreadPoolSingleton;
import com.ht.cloud.service.impl.CacheService;
import com.ht.cloud.utils.CollectionUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.utils.ThreadUtil;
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
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: 常规类型遥测包对象
 * @author: JiachengLai
 * @create: 2021-01-08
 **/

@Getter
@Setter
@Slf4j
public class RegularTelemetryPackage extends BaseTelemetryPackage {

    private BPackage pkg;                       // 对应的遥测包
    private List<BParam> params;                // 遥测包对应的遥测参数

    public RegularTelemetryPackage(BSatellite satellite,
                                   Long taskId, LocalDateTime insertTime,
                                   BPackage pkg, DelayFlagEnum delayFlag, Boolean valid, Boolean unpackParam,
                                   String data) {
        this.satellite = satellite;
        this.insertTime = insertTime;
        this.taskId = taskId;
        this.pkg = pkg;
        this.params = CacheService.getPkgBParams(pkg.getId());
        this.delayFlag = delayFlag;
        this.valid = valid;
        this.unpackParam = unpackParam;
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

    /**
     * 适用于常规类型遥测帧
     */
    public static void searchAll(PackageSearchResult packageSearchResult,
                                 BSatellite satellite, TelemetryParseConfig parseConfig,
                                 RegularTelemetryFrame preFrame,
                                 Boolean frameValid, String searchData,
                                 Integer searchIndex)
            throws Exception {
        Long satelliteId = satellite.getId();
        int searchDataLen = searchData.length();
        Matcher pkgMatcher = CacheService.getPkgPattern(satelliteId).matcher(searchData);
        int pkcCount = -1; // 用于判断是否上帧遗留包
        while (pkgMatcher.find(searchIndex)) {
            pkcCount++;
            /* 获取包标识(1B)+包顺序控制(2B)+包长(2B) */
            String group = pkgMatcher.group(2);
            /* 获取遥测包类型(1B) */
            String pkgType = group.substring(0, 2);
            BPackage pkg = CacheService.getBPackage(satelliteId, pkgType);
            /* 获取延遥标识，版本号(000)+类型(0)+副导头标识(0)+延遥标识(0/1)+固定位(000)-->00/04 */
            DelayFlagEnum delayFlagEnum = "4".equals(pkgMatcher.group(1)) ? DelayFlagEnum.DELAYED : DelayFlagEnum.REALTIME;
            /* 设置下次搜索起始位置 */
            int start = pkgMatcher.start();
            int dataStart = start + 12;
            int dataEnd = dataStart + ((pkg.getPkgLen() + 1) << 1);
            /* 判断数据域是否完整 */
            if (dataEnd > searchDataLen) {
                // 遥测包数据不完整，有部分数据在下一遥测帧
                break;
            }
            searchIndex = dataEnd;

            /* 判断是否跳过延遥包 */
            if (parseConfig.getSkipDelayedPackage() && delayFlagEnum == DelayFlagEnum.DELAYED) {
                continue;
            }

            /* 获取包数据域 */
            String data = searchData.substring(dataStart, dataEnd);
            RegularTelemetryPackage regularTelemetryPackage = new RegularTelemetryPackage(
                    satellite, parseConfig.getTelemetryPlanId(), parseConfig.getFrameInsertTime(),
                    pkg, delayFlagEnum, frameValid, parseConfig.getParseParam(), data);

            /* 判断是否为延时固定遥测包 */
            if (regularTelemetryPackage.isFixedPackage()) {
                packageSearchResult.addDelayedFixedPackage(regularTelemetryPackage);
                continue;
            }

            /* 判断是否上一遥测帧遗留包,只有处理第一个遥测包时判断 */
            if (pkcCount == 0 && preFrame != null) {
                String preFrameLeftData = preFrame.getLeftData();
                if (StrUtil.isNotBlank(preFrameLeftData)) {
                    /* 设置遗留包解析配置为上一帧解析配置 */
                    regularTelemetryPackage.setInsertTime(preFrame.getInsertTime());
                    packageSearchResult.setLeftPackage(regularTelemetryPackage);
                    continue;
                }
            }

            packageSearchResult.addPackages(regularTelemetryPackage);
        }
        packageSearchResult.fixDelayPkgSatelliteTime();
        /* 设置遗留遥测包数据 */
        if (searchIndex != searchDataLen) {
            packageSearchResult.setLeftData(searchData.substring(searchIndex));
        }

        packageSearchResult.setSatellite(satellite);
    }

    public BPackageData unpack() {
        /* 判断遥测包内是否存在遥测参数 */
        List<BParam> bParams = this.getParams();
        if (bParams == null) {
            log.error("{},无此类型包（{}）参数", this.satellite.getCnName(), this.pkg.getPkgCode());
            return null;
        }

        /*  包数据组装 */
        BPackageData pkgData = new BPackageData(
                this.data, this.delayFlag.isDelayed(), this.valid,
                this.satelliteTime, this.insertTime,
                this.satellite.getId(), this.pkg.getId(), this.taskId);
        pkgData.setBPackage(this.pkg);

        /* 判断是否需要进行参数解析 */
        if (!this.unpackParam) {
            // 无需进行参数解析直接返回
            return pkgData;
        }

        /* 遥测包各参数解析 */
        pkgData.setParamDataList(unpackParams(params));
        return pkgData;
    }

    /**
     * 遥测帧拆参
     *
     * @param params 需要解析的遥测参数
     */
    private List<BParamData> unpackParams(List<BParam> params) {
        final int bParamsNum = params.size();
        final CountDownLatch latch = new CountDownLatch(bParamsNum);
        List<BParamData> paramDataList = Collections.synchronizedList(new ArrayList<>(bParamsNum));

        for (int i = 0; i < bParamsNum; i++) {
            int finalI = i;
            IOBoundThreadPoolSingleton.getInstance().execute(() -> {
                BParam param = params.get(finalI);
                Long paramId = param.getId();
                ProtocolParam protocolParam = CacheService.getParamIdProtocolParamCache(paramId);

                try {
                    /* 开始解析参数 */
                    BParamData paramData = protocolParam.unpack(
                            this.taskId, this.delayFlag,
                            ProtocolParam.extractUnmaskedRawValueHex(param, data),
                            this.satelliteTime, this.insertTime, SaveDataSource.TD_ENGINE);

                    if (paramData != null) {
                        if (this.delayFlag == DelayFlagEnum.REALTIME) {
                            // 仅缓存实遥数据
                            CacheService.cacheParamData(paramId, paramData);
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

        ThreadUtil.safeAwait(latch, 30, TimeUnit.SECONDS);
        return paramDataList;
    }

    /**
     * 从固定遥测包提取星时
     */
    private LocalDateTime extractSatelliteTime() throws Exception {
        /* 获取星时配置 */
        Long satelliteId = satellite.getId();
        BSatellite.RegularFrameParseConfig frameParseConfig = satellite.getRegularFrameParseConfig();

        /* 计算当前星时 */
        String second = ProtocolParam.extractMaskedRawValueHex(CacheService.getBParam(satelliteId, "YY001"), this.data);
        String millisecond = ProtocolParam.extractMaskedRawValueHex(CacheService.getBParam(satelliteId, "YY002"), this.data);
        LocalDateTime satelliteTime = frameParseConfig.getSatelliteTimeBaseTime()
                .plusSeconds(Long.parseLong(second, 16))
                .plusNanos(HexUtil.toLongDec(millisecond, RadixEnum.HEX) * 1000000);

        /* 将解析出的星时置入缓存 */
        CacheService.cacheSatelliteTime(satelliteId, this.delayFlag, satelliteTime);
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
        private RegularTelemetryPackage leftPackage;
        /**
         * 实时固定遥测包
         */
        private RegularTelemetryPackage fixedPackage;
        /**
         * 延遥固定遥测包
         */
        private List<RegularTelemetryPackage> delayedFixedPackages = new ArrayList<>();
        /**
         * 遥测帧数据域中的遥测包（除去延遥固定遥测包、与上一帧遗留包）
         * 遥测包数量不会超过20，设定初始容量防止扩容
         */
        private List<RegularTelemetryPackage> normalPackages = new ArrayList<>(20);
        /**
         * 上一帧遗留数据
         */
        private String leftData;

        /**
         * 需要拆参的遥测包
         * 遥测包数量不会超过20，设定初始容量防止扩容
         */
        private List<RegularTelemetryPackage> handlePackages = new ArrayList<>(20);

        public void setSatellite(BSatellite satellite) {
            this.satellite = satellite;
            this.satelliteId = satellite.getId();
        }

        public void setFixedPackage(RegularTelemetryPackage fixedPackage) throws Exception {
            /* 提取星时 */
            LocalDateTime satelliteTime = fixedPackage.extractSatelliteTime();
            /* 设置插入时间*/
            LocalDateTime frameInsertTime = fixedPackage.getInsertTime();
            /* 设置包时间配置配置 */
            fixedPackage.setParseTimeConfig(satelliteTime, frameInsertTime);
            /* 设置包对象 */
            this.fixedPackage = fixedPackage;
            this.handlePackages.add(fixedPackage);
        }

        public void setLeftPackage(RegularTelemetryPackage leftPackage) {
            /* 设置遗留包星时为上一帧星时 */
            DelayFlagEnum delayFlag = leftPackage.getDelayFlag();
            LocalDateTime satelliteTime = CacheService.getSatelliteTime(this.satelliteId, delayFlag);
            if (satelliteTime == null) {
                return;
            }
            /* 设置遗留包插入时间为上一帧插入时间 */
            LocalDateTime frameInsertTime = leftPackage.getInsertTime();
            /* 设置包时间配置配置 */
            leftPackage.setParseTimeConfig(satelliteTime, frameInsertTime);
            /* 设置包对象 */
            this.leftPackage = leftPackage;
            this.handlePackages.add(leftPackage);
        }

        public void addDelayedFixedPackage(RegularTelemetryPackage pkg) throws Exception {
            /* 提取星时 */
            LocalDateTime satelliteTime = pkg.extractSatelliteTime();
            /* 设置插入时间*/
            LocalDateTime frameInsertTime = pkg.getInsertTime();
            /* 设置包时间配置配置 */
            pkg.setParseTimeConfig(satelliteTime, frameInsertTime);
            /* 设置包对象 */
            this.delayedFixedPackages.add(pkg);
            this.handlePackages.add(pkg);
        }

        public void addPackages(RegularTelemetryPackage pkg) {
            /* 获取星时 */
            DelayFlagEnum delayFlag = pkg.getDelayFlag();
            LocalDateTime satelliteTime = CacheService.getSatelliteTime(this.satelliteId, delayFlag);
            if (delayFlag == DelayFlagEnum.DELAYED && satelliteTime == null) {
                log.error("{},当前暂无delayedSatelliteTime，当前遥测帧延时遥测包{}已被丢弃！", this.satellite.getCnName(), pkg.getPkg().getPkgDesc());
                return;
            }

            /* 设置插入时间*/
            LocalDateTime frameInsertTime = pkg.getInsertTime();
            /* 设置包时间配置配置 */
            pkg.setParseTimeConfig(satelliteTime, frameInsertTime);
            /* 设置包对象 */
            this.normalPackages.add(pkg);
            this.handlePackages.add(pkg);
        }

        public void fixDelayPkgSatelliteTime() {
            if (CollectionUtil.isEmpty(this.delayedFixedPackages)) {
                return;
            }

            LocalDateTime satelliteTime = this.delayedFixedPackages.get(this.delayedFixedPackages.size() - 1).getSatelliteTime();
            /* 将本帧所有的延遥包星时都改为延遥固定遥测帧星时 */
            this.normalPackages.forEach(normalPackage -> {
                if (normalPackage.getDelayFlag() == DelayFlagEnum.DELAYED) {
                    normalPackage.setSatelliteTime(satelliteTime);
                }
            });
        }

        public void printPackages() {
            List<String> pkgDescList = handlePackages.stream()
                    .map(e -> (e.getDelayFlag() == DelayFlagEnum.DELAYED ? "延时" : "实时") + e.getPkg().getPkgDesc())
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
