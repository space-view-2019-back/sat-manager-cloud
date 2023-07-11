package com.ht.cloud.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.ht.cloud.bo.ParamProcessCache;
import com.ht.cloud.bo.frame.RegularTelemetryFrame;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.bo.param.factory.CustomizedParamDataFactory;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.DelayFlagEnum;
import com.ht.cloud.enums.ProcIdTypeEnum;
import com.ht.cloud.utils.CacheUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.ThreadUtil;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-25
 */
@Slf4j
public class CacheService extends CacheUtil {
    /* ++++++++++++++++++++++++++++++++++BSatellite相关缓存++++++++++++++++++++++++++++++++++ */
    /**
     * 卫星对象缓存
     */
    private static Map<Long, BSatellite> satelliteCache;

    /* ++++++++++++++++++++++++++++++++++BParam相关缓存++++++++++++++++++++++++++++++++++ */

    /**
     * 遥测参数代号与遥测参数映射缓存
     * key-satelliteId+paramCode
     * value-BParam
     */
    private static Map<String, BParam> paramCodeBParamCache;


    /**
     * 遥测参数代号与遥测参数映射缓存
     * key-paramId
     * value-BParam
     */
    private static Map<Long, BParam> paramIdBParamCache;

    /* ++++++++++++++++++++++++++++++++++BPackage相关缓存++++++++++++++++++++++++++++++++++ */
    /**
     * 卫星与遥测包基础数据缓存
     * key-satelliteId
     * value-List<BPackage>
     */
    private static Map<Long, List<BPackage>> satIdPkgsMap;

    /**
     * 遥测包基础数据缓存
     * key-satelliteId+pkgFlag
     * value-BPackage
     */
    private static Map<String, BPackage> pkgFlagPkgsMap;

    /**
     * 遥测参数代号与遥测参数映射缓存
     * key-pkgId
     * value-BPackage
     */
    private static Map<Long, BPackage> pkgIdBPkgCache;

    /**
     * 遥测包对应的遥测参数缓存
     * key-pkgId
     * value-BParams
     */
    private static Map<Long, List<BParam>> pkgBParamsCache;

    /* ++++++++++++++++++++++++++++++++++RegularTelemetryFrame解析相关缓存++++++++++++++++++++++++++++++++++ */
    /**
     * 遥测参数解析映射存储
     * key-参数id
     * value-CaffeineCache<rawValue,ParamProcessCache>
     * 单星内存占用约50MB
     */
    private static Cache<Long, Cache<String, ParamProcessCache>> paramIdCaffeineCacheMap = Caffeine.newBuilder().build();

    /**
     * 参数id与参数解析器映射缓存
     * key-参数id
     * value-ProtocolParam
     */
    private static Map<Long, ProtocolParam> paramIdProtocolParamMap;

    /**
     * 遥测帧数据缓存，用于遥测帧去重
     * key-satelliteId
     * value-CaffeineCache<frame,flag>
     */
    private static Cache<Long, Cache<String, Integer>> satelliteIdFrameCacheMap = Caffeine.newBuilder().build();

    /**
     * 遥测帧匹配模式缓存
     * key-satelliteId
     * value-Pattern
     */
    private static Map<Long, Pattern> framePatternCache;

    /**
     * 遥测包匹配模式缓存
     * key-satelliteId
     * value-Pattern
     */
    private static Map<Long, Pattern> pkgPatternCache;

    /**
     * 遥测参数数据缓存（用于组装自定义遥测参数）
     * key-paramId
     * value-BParamData
     */
    private static Map<Long, BParamData> paramIdParamDataMap = new ConcurrentHashMap<>();

    /**
     * 卫星实遥/延遥当前解析星上时间缓存
     * key-satelliteId+delayFlag
     * value-SatelliteTime
     */
    private static Cache<String, LocalDateTime> satelliteTimeCache = Caffeine.newBuilder().expireAfterWrite(Duration.ofMinutes(10)).build();

    /**
     * 微厘卫星实遥/延遥当前解析星上时间缓存
     * key-satelliteId+delayFlag+satelliteTime
     * value-count
     */
    private static Cache<String, AtomicInteger> alnesSatelliteTimeCache = Caffeine.newBuilder().maximumSize(999).expireAfterWrite(Duration.ofMinutes(10)).build();

    /**
     * 卫星遥测帧解析对象缓存
     * key-satelliteId
     * value-RegularTelemetryFrame
     */
    private static Map<Long, RegularTelemetryFrame> RegularTelemetryFrameCache = new HashMap<>();

    /* ++++++++++++++++++++++++++++++++++自定义包/自定义参相关缓存++++++++++++++++++++++++++++++++++ */
    /**
     * 卫星自定义包id-自定义包映射缓存
     * key-自定义包id
     * value-自定义遥测包List
     */
    private static Map<Long, BCustomizedPackage> satIdCustomizedPackagesCache;

    /**
     * 卫星自定义参数缓存
     * key-satelliteId
     * value-自定义参数List
     */
    private static Map<Long, List<BCustomizedParam>> satIdCustomizedParamsCache;

    /**
     * 自定义参数id-自定义参数解析工厂映射缓存
     * key-自定义参数id
     * value-自定义参数解析工厂
     */
    private static Map<Long, CustomizedParamDataFactory> paramIdCustomizedParamDataFactoryMap;

    /**
     * 缓存是否建立完毕
     */
    private static boolean ready;

    static {
        /* 等待ServiceUtil初始化完毕 */
        ServiceUtil.waitForInitialization();
        log.info("========遥测解析微服务热点数据开始创建...==========");
        buildSatelliteCache();
        buildSatIdPkgListCache();
        buildPkgFlagPkgsCache();
        buildPkgPatternCache();
        buildFramePatternCache();
        buildPkgIdBPackageCache();
        buildPkgBParamsCache();
        buildParamCodeBParamCache();
        buildParamIdBParamCache();
        buildParamIdProtocolParamCache();
        buildSatIdCustomizedPackagesCache();
        buildSatIdCustomizedParamsCache();
        buildParamIdCustomizedParamDataFactoryCache();
        ready = true;
        log.info("========遥测解析微服务热点数据创建完毕==========");
    }

    /**
     * 等待缓存数据建立完毕
     */
    public static void waitForInitialization() {
        while (!ready) {
            ThreadUtil.safeSleep(500);
        }
    }

    /**
     * 建立satelliteID+paramCode-bParam映射缓存
     */
    private static void buildParamCodeBParamCache() {
        paramCodeBParamCache = ServiceUtil.getParamService()
                .list()
                .stream()
                .collect(Collectors.toMap(e -> e.getSatelliteId() + e.getParaCode(), e -> e));
        log.info("========satelliteID+paramCode-bParam映射创建完毕...==========");
    }

    /**
     * 获取遥测参数配置
     */
    public static BParam getBParam(Long satelliteId, String paramCode) {
        return paramCodeBParamCache.get(satelliteId + paramCode);
    }

    /**
     * 建立satelliteID+paramCode-bParam映射缓存
     */
    private static void buildParamIdBParamCache() {
        paramIdBParamCache = ServiceUtil
                .getParamService()
                .list()
                .stream()
                .collect(Collectors.toMap(BParam::getId, e -> e));
        log.info("========paramId-bParam映射创建完毕...==========");
    }

    /**
     * 获取遥测参数配置
     */
    public static BParam getBParam(Long paramId) {
        return paramIdBParamCache.get(paramId);
    }


    /**
     * 建立卫星缓存
     * key-satlliteId
     * value-BSatellite
     */
    private static void buildSatelliteCache() {
        satelliteCache = ServiceUtil.getSatelliteService()
                .list()
                .stream()
                .collect(Collectors.toMap(BSatellite::getId, e -> e));
        log.info("========satelliteID-bSatellite映射创建完毕...==========");
    }

    /**
     * 获取卫星缓存
     *
     * @param satelliteId 卫星id
     */
    public static BSatellite getSatellite(Long satelliteId) {
        return satelliteCache.get(satelliteId);
    }

    /**
     * 缓存卫星遥测参数数据
     *
     * @param paramId   参数id
     * @param paramData 待缓存的遥测参数
     */
    public static void cacheParamData(Long paramId, BParamData paramData) {
        if (paramData.getDelayFlag()) {
            log.error("禁止缓存卫星延遥数据！");
            return;
        }
        paramIdParamDataMap.put(paramId, paramData);
    }

    /**
     * 获取卫星遥测参数数据缓存
     *
     * @param paramId 参数id
     */
    public static BParamData getParamData(Long paramId) {
        return paramIdParamDataMap.get(paramId);
    }

    /**
     * 获取遥测参数工程值
     *
     * @param paramId 参数id
     */
    public static Double getParamValue(Long paramId) {
        BParamData paramData = getParamData(paramId);
        if (paramData == null) {
            return null;
        }
        return paramData.getParamValue();
    }

    /**
     * 获取遥测参数工程值
     *
     * @param satelliteId 卫星id
     * @param paramCode   参数代号
     */
    public static Double getParamValue(Long satelliteId, String paramCode) {
        return getParamValue(getBParam(satelliteId, paramCode).getId());
    }

    /**
     * 判断遥测帧是否重复
     */
    public static Boolean isFrameExist(Long satelliteId, String frame) {
        Cache<String, Integer> frameCacheMap = satelliteIdFrameCacheMap.getIfPresent(satelliteId);
        if (ObjectUtil.isNull(frameCacheMap)) {
            return false;
        }
        return ObjectUtil.isNotNull(frameCacheMap.getIfPresent(frame));
    }

    public static void recordFrame(Long satelliteId, String frame) {
        Cache<String, Integer> frameCacheMap = satelliteIdFrameCacheMap.getIfPresent(satelliteId);
        /* 先判断对应卫星是否存在帧缓存Map */
        if (ObjectUtil.isNull(frameCacheMap)) {
            frameCacheMap = Caffeine
                    .newBuilder()
                    .maximumSize(256)
                    .build();
            satelliteIdFrameCacheMap.put(satelliteId, frameCacheMap);
        }
        /* 将源码值与工程值映射关系置入缓存 */
        frameCacheMap.put(frame, 1);
    }

    /**
     * 缓存参数解析映射
     */
    public static void putParamProcessCache(Long paramId, String unmaskedRawValue, String rawValue, Double paramValue, String paramValueDetail) {
        Cache<String, ParamProcessCache> rawValueParamProcessCacheMap = paramIdCaffeineCacheMap.getIfPresent(paramId);
        /* 先判断对应参数是否存在缓存 */
        if (rawValueParamProcessCacheMap == null) {
            rawValueParamProcessCacheMap = Caffeine
                    .newBuilder()
                    .maximumSize(65536)
                    .build();
            paramIdCaffeineCacheMap.put(paramId, rawValueParamProcessCacheMap);
        }

        /* 将源码值与工程值映射关系置入缓存 */
        rawValueParamProcessCacheMap.put(unmaskedRawValue, new ParamProcessCache(rawValue, paramValue, paramValueDetail));
    }


    /**
     * 获取参数解析缓存
     *
     * @param paramId  参数id
     * @param rawValue 源码值
     */
    public static ParamProcessCache getParamProcessCache(Long paramId, String rawValue) {
        Cache<String, ParamProcessCache> rawValueParamProcessCacheMap = paramIdCaffeineCacheMap.getIfPresent(paramId);
        if (rawValueParamProcessCacheMap == null) {
            return null;
        }
        return rawValueParamProcessCacheMap.getIfPresent(rawValue);
    }

    /**
     * 建立遥测帧正则匹配模式缓存
     */
    private static void buildFramePatternCache() {
        List<BSatellite> satellites = ServiceUtil.getSatelliteService()
                .lambdaQuery()
                .isNotNull(BSatellite::getFrameParseConfig)
                .list();

        framePatternCache = new HashMap<>();
        satellites.forEach(satellite -> {
            BSatellite.FrameTypeEnum frameType = satellite.getFrameType();
            String frameRegex = null;
            switch (frameType) {
                case REGULAR:
                    frameRegex = satellite.getRegularFrameParseConfig().getFrameRegex();
                    break;
                case ALNES:
                    break;
            }
            if (frameRegex != null) {
                framePatternCache.put(satellite.getId(), Pattern.compile(frameRegex));
            }
        });
        log.info("========framePatternCache映射创建完毕...==========");
    }

    /**
     * 获取遥测帧数据模式缓存
     */
    public static Pattern getFramePattern(Long satelliteId) {
        return framePatternCache.get(satelliteId);
    }

    /**
     * 建立遥测包正则匹配模式缓存
     */
    private static void buildPkgPatternCache() {
        List<BSatellite> satellites = ServiceUtil.getSatelliteService().lambdaQuery()
                .eq(BSatellite::getFrameType, BSatellite.FrameTypeEnum.REGULAR)
                .list();

        pkgPatternCache = new HashMap<>();
        satellites.forEach(satellite -> {
            Long satelliteId = satellite.getId();
            List<BPackage> packages = satIdPkgsMap.get(satelliteId);

            StringBuilder regexBuilder = new StringBuilder("0(0|4)(");
            for (BPackage pkg : packages) {
                regexBuilder.append(String.format("(%s)", pkg.getPkgFlag()))
                        .append("[0-9A-F]{4}")
                        .append(String.format("(%s)", HexUtil.toFixedLengthHexString(pkg.getPkgLen(), 4)))
                        .append("|");
            }
            regexBuilder.deleteCharAt(regexBuilder.length() - 1);
            regexBuilder.append(")");

            Pattern pattern = Pattern.compile(regexBuilder.toString());
            pkgPatternCache.put(satelliteId, pattern);
        });
        log.info("========pkgPatternCache映射创建完毕...==========");
    }

    /**
     * 获取遥测包数据模式缓存
     */
    public static Pattern getPkgPattern(Long satelliteId) {
        return pkgPatternCache.get(satelliteId);
    }

    /**
     * 建立遥测包基础数据缓存
     */
    private static void buildPkgFlagPkgsCache() {
        pkgFlagPkgsMap = new HashMap<>();
        satIdPkgsMap.forEach((satelliteId, packages) -> {
            packages.forEach(pkg -> {
                String pkgFlag = pkg.getPkgFlag();
                pkgFlagPkgsMap.put(satelliteId + pkgFlag, pkg);
            });
        });
        log.info("========pkgFlag-pkgs映射创建完毕...==========");
    }

    /**
     * 获取遥测包基础数据缓存
     *
     * @param satelliteId 卫星id
     * @param pkgCode     遥测包标识
     */
    public static BPackage getBPackage(Long satelliteId, String pkgCode) {
        return pkgFlagPkgsMap.get(satelliteId + pkgCode);
    }


    /**
     * 建立pkgId-bPackage映射缓存
     */
    private static void buildPkgIdBPackageCache() {
        pkgIdBPkgCache = ServiceUtil
                .getPackageService()
                .list()
                .stream()
                .collect(Collectors.toMap(BPackage::getId, e -> e));
        log.info("========pkgId-bPackage映射创建完毕...==========");
    }

    /**
     * 获取遥测包配置
     */
    public static BPackage getBPackage(Long pkgId) {
        return pkgIdBPkgCache.get(pkgId);
    }

    /**
     * 建立遥测包与遥测参数的缓存（仅用于遥测解析，因为会过滤掉解析规则错误的参数）
     */
    private static void buildPkgBParamsCache() {
        pkgBParamsCache = ServiceUtil.getParamService()
                .lambdaQuery()
                .isNotNull(BParam::getPkgId)
                .ne(BParam::getProcId, ProcIdTypeEnum.UNKNOWN.getType())
                .isNotNull(BParam::getParaOffset)
                .isNotNull(BParam::getParaLen)
                .list()
                .stream()
                .collect(Collectors.groupingBy(BParam::getPkgId));

        Iterator<Map.Entry<Long, List<BParam>>> pkgBParamsCacheIterator = pkgBParamsCache.entrySet().iterator();
        while (pkgBParamsCacheIterator.hasNext()) {
            Map.Entry<Long, List<BParam>> entry = pkgBParamsCacheIterator.next();
            Long pkgId = entry.getKey();
            List<BParam> params = entry.getValue();

            BPackage pkg = getBPackage(pkgId);
            if (pkg == null) {
                pkgBParamsCacheIterator.remove();
                continue;
            }
            Iterator<BParam> iterator = params.iterator();
            while (iterator.hasNext()) {
                BParam param = iterator.next();
                Integer paraOffset = param.getParaOffset();
                Integer paraLen = param.getParaLen();
                Integer pkgLen = pkg.getPkgLen();
                if (paraOffset + paraLen > (pkgLen + 1)) {
                    log.info("卫星{}中参数{}错误，包长度:{}，paraOffset:{}，paraLen:{}，已移除！",
                            param.getSatelliteId(), param.getParaCode(), pkgLen, paraOffset, paraLen);
                    iterator.remove();
                }
            }
        }
        log.info("========pkgId-bParams映射创建完毕...==========");
    }

    /**
     * 获取遥测包对应的遥测参数列表
     */
    public static List<BParam> getPkgBParams(Long pkgId) {
        return pkgBParamsCache.get(pkgId);
    }

    /**
     * 建立satId与pkgList之间的缓存
     */
    private static void buildSatIdPkgListCache() {
        satIdPkgsMap = ServiceUtil.getPackageService()
                .lambdaQuery()
                .orderByAsc(BPackage::getUpdateTime)
                .list()
                .stream()
                .collect(Collectors.groupingBy(BPackage::getSatelliteId));
        log.info("========卫星ID-遥测包映射创建完毕...==========");
    }

    /**
     * 缓存各星遥测帧解析对象
     */
    public static void cacheRegularTelemetryFrame(RegularTelemetryFrame frame) {
        RegularTelemetryFrame preFrame = frame.getPreFrame();
        if (preFrame != null) {
            /* 手动中断引用链，避免循环引用 */
            preFrame.setPreFrame(null);
        }
        RegularTelemetryFrameCache.put(frame.getSatelliteId(), frame);
    }

    /**
     * 获取各星遥测帧解析对象缓存
     */
    public static RegularTelemetryFrame getRegularTelemetryFrame(Long satelliteId) {
        return RegularTelemetryFrameCache.get(satelliteId);
    }

    /**
     * 缓存微厘卫星实遥/延遥当前解析星上时间
     */
    public static void cacheAlnesSatelliteTime(Long satelliteId, DelayFlagEnum delayFlagEnum, LocalDateTime satelliteTime) {
        String key = satelliteId.toString() + delayFlagEnum + satelliteTime;
        AtomicInteger counter = alnesSatelliteTimeCache.getIfPresent(key);
        if (counter == null) {
            alnesSatelliteTimeCache.put(key, new AtomicInteger(1));
        } else {
            counter.incrementAndGet();
        }
    }

    /**
     * 获取微厘卫星实遥/延遥当前解析星上时间
     */
    public static LocalDateTime getAlnesSatelliteTime(Long satelliteId, DelayFlagEnum delayFlagEnum, LocalDateTime satelliteTime) {
        AtomicInteger counter = alnesSatelliteTimeCache.getIfPresent(satelliteId.toString() + delayFlagEnum + satelliteTime);
        return satelliteTime.plusNanos(1000000 * counter.get());
    }

    /**
     * 缓存卫星实遥/延遥当前解析星上时间
     */
    public static void cacheSatelliteTime(Long satelliteId, DelayFlagEnum delayFlagEnum, LocalDateTime satelliteTime) {
        satelliteTimeCache.put(satelliteId.toString() + delayFlagEnum, satelliteTime);
    }

    /**
     * 获取卫星实遥/延遥当前解析星上时间缓存
     */
    public static LocalDateTime getSatelliteTime(Long satelliteId, DelayFlagEnum delayFlag) {
        return satelliteTimeCache.getIfPresent(satelliteId.toString() + delayFlag);
    }

    /**
     * 建立参数id与参数解析器映射缓存
     */
    private static void buildParamIdProtocolParamCache() {
        paramIdProtocolParamMap = new HashMap<>();
        paramIdBParamCache.forEach((paramId, param) -> {
            BSatellite satellite = getSatellite(param.getSatelliteId());
            paramIdProtocolParamMap.put(paramId, ProtocolParam.make(satellite, param));
        });
        log.info("========paramId-protocolParam映射创建完毕...==========");
    }

    /**
     * 获取参数解析器
     *
     * @param paramId 参数id
     */
    public static ProtocolParam getParamIdProtocolParamCache(Long paramId) {
        return paramIdProtocolParamMap.get(paramId);
    }

    /**
     * 建立卫星自定义包id-自定义包映射缓存
     */
    private static void buildSatIdCustomizedPackagesCache() {
        satIdCustomizedPackagesCache = new HashMap<>();
        ServiceUtil.getCustomizedPackageService()
                .list()
                .forEach((cusPkg) -> {
                    satIdCustomizedPackagesCache.put(cusPkg.getId(), cusPkg);
                });
    }

    /**
     * 获取自定义包缓存
     *
     * @param pkgId 自定义遥测包id
     */
    public static BCustomizedPackage getCustomizedPackage(Long pkgId) {
        return satIdCustomizedPackagesCache.get(pkgId);
    }

    /**
     * 建立卫星自定义参数缓存
     */
    private static void buildSatIdCustomizedParamsCache() {
        satIdCustomizedParamsCache = new HashMap<>();
        ServiceUtil.getCustomizedParamService()
                .list()
                .stream()
                .collect(Collectors.groupingBy(BCustomizedParam::getSatelliteId))
                .forEach((satId, params) -> {
                    satIdCustomizedParamsCache.put(satId, params);
                });
    }

    /**
     * 获取卫星自定义参数缓存
     *
     * @param satId 卫星id
     */
    public static List<BCustomizedParam> getCustomizedParam(Long satId) {
        return satIdCustomizedParamsCache.get(satId);
    }

    /**
     * 建立自定义参数id-自定义参数解析工厂映射缓存
     */
    private static void buildParamIdCustomizedParamDataFactoryCache() {
        paramIdCustomizedParamDataFactoryMap = new HashMap<>();
        satIdCustomizedParamsCache.forEach((satId, params) -> {
            BSatellite satellite = getSatellite(satId);
            params.forEach(param -> {
                paramIdCustomizedParamDataFactoryMap.put(param.getId(), CustomizedParamDataFactory.make(satellite, param));
            });
        });
    }

    /**
     * 获取自定义参数解析工厂缓存
     */
    public static CustomizedParamDataFactory getCustomizedParamDataFactory(Long customizedParamId) {
        return paramIdCustomizedParamDataFactoryMap.get(customizedParamId);
    }
}
