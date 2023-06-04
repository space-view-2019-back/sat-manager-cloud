package com.ht.cloud.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.ht.cloud.bo.ParamProcessCache;
import com.ht.cloud.bo.frame.AlnesTypeTelemetryFrame;
import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.bo.param.ProtocolParam;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.ProcIdTypeEnum;
import com.ht.cloud.exception.ParamDataNullException;
import com.ht.cloud.service.ICustomRedisService;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
    /**
     * 卫星对象缓存
     */
    private static Map<Long, BSatellite> satelliteCache;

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

    /**
     * 遥测参数数据缓存（用于组装自定义遥测参数）
     * key - satelliteId_paramId
     * value - BParamData
     */
    private static Map<String, BParamData> paramIdParamDataMap = new ConcurrentHashMap<>();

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
    private static Map<Long, ProtocolParam> paramIdProtocolParamMap = new HashMap<>();

    /**
     * 遥测帧数据缓存
     * key-satelliteId
     * value-CaffeineCache<frame,flag>
     */
    private static Cache<Long, Cache<String, Integer>> satelliteIdFrameCacheMap = Caffeine.newBuilder().build();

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
    private static Map<Long, BPackage> pkgIdBPackageCache;

    /**
     * 遥测包对应的遥测参数缓存
     * key-pkgId
     * value-BParams
     */
    private static Map<Long, List<BParam>> pkgBParamsCache;

    /**
     * 卫星遥测帧解析对象缓存
     * key-satelliteId
     * value-SuSatTypeTelemetryFrame
     */
    private static Map<Long, SuSatTypeTelemetryFrame> suSatTypeTelemetryFrameCache = new HashMap<>();

    /**
     * 卫星遥测帧解析对象缓存
     * key-satelliteId+delayFlag
     * value-AlnesTypeTelemetryFrame
     */
    private static Map<String, AlnesTypeTelemetryFrame> alnesTypeTelemetryFrameCache = new HashMap<>();

    /**
     * 微厘遥测星时重复计数
     */
    private static Map<String, String> alnesSatelliteTimeCountCache = new HashMap<>();

    /**
     * 卫星实遥/延遥当前解析星上时间缓存
     * key-satelliteId+delayFlag
     * value-SatelliteTime
     */
    private static Cache<String, LocalDateTime> satelliteTimeCache = Caffeine.newBuilder().expireAfterWrite(Duration.ofMinutes(10)).build();

    /**
     * 遥测帧匹配模式缓存
     * key-satelliteId
     * value-Pattern
     */
    private static Map<Long, Pattern> framePatternCache = new HashMap<>();

    /**
     * 遥测包匹配模式缓存
     * key-satelliteId
     * value-Pattern
     */
    private static Map<Long, Pattern> pkgPatternCache = new HashMap<>();

    /**
     * paramIdParamDataMap数据超时时间，单位秒
     */
    private static final Integer PARAMID_PARAMDATA_MAP_EXPIRE_TIME = 120;

    /**
     * 缓存是否建立完毕
     */
    public static Boolean ready = false;

    static {
        /* 等待ServiceUtil初始化完毕 */
        while (!ServiceUtil.ready) {
            ThreadUtil.safeSleep(300);
        }
        log.info("========遥测解析微服务热点数据开始创建...==========");
        buildSatelliteCache();
        buildSatIdPkgListCache();
        buildPkgFlagPkgsCache();
        buildPkgPatternCache();
        buildFramePatternCache();
        buildPkgBParamsCache();
        buildPkgIdBPackageCache();
        buildParamCodeBParamCache();
        buildParamIdBParamCache();
        buildParamIdProtocolParamCache();
        ready = true;
        log.info("========遥测解析微服务热点数据创建完毕==========");
    }

    /**
     * 建立satelliteID+paramCode-bParam映射缓存
     */
    public static void buildParamCodeBParamCache() {
        paramCodeBParamCache = new HashMap<>();
        ServiceUtil.getParamService().list()
                .forEach(param -> {
                    paramCodeBParamCache.put(param.getSatelliteId() + param.getParaCode(), param);
                });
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
    public static void buildParamIdBParamCache() {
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
    public static void buildSatelliteCache() {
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
     * @param satelliteId 卫星id
     * @param paramId     参数id
     * @param paramData   待缓存的遥测参数
     */
    public static void cacheParamData(Long satelliteId, Long paramId, BParamData paramData) {
        if (paramData.getDelayFlag()) {
            log.error("禁止缓存卫星延遥数据！");
            return;
        }
        paramIdParamDataMap.put(satelliteId + paramId.toString(), paramData);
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
    public static void putParamProcessCache(Long paramId, String rawValue, Double paramValue, String paramValueDetail) {
        Cache<String, ParamProcessCache> rawValueParamProcessCacheMap = paramIdCaffeineCacheMap.getIfPresent(paramId);
        /* 先判断对应参数是否存在缓存 */
        if (rawValueParamProcessCacheMap == null) {
            rawValueParamProcessCacheMap = Caffeine
                    .newBuilder()
                    .maximumSize(40000)
                    .build();
            paramIdCaffeineCacheMap.put(paramId, rawValueParamProcessCacheMap);
        }

        /* 将源码值与工程值映射关系置入缓存 */
        rawValueParamProcessCacheMap.put(rawValue, new ParamProcessCache(paramValue, paramValueDetail));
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
     * 获取卫星遥测参数数据
     *
     * @param satelliteId   卫星id
     * @param paramId       参数id
     * @param satelliteTime 当前帧星时
     */
    public static BParamData getParamData(Long satelliteId, Long paramId, LocalDateTime satelliteTime) {
        BParamData paramData = paramIdParamDataMap.get(satelliteId + paramId);
        if (ObjectUtil.isNull(paramData)) {
            return null;
        }
        LocalDateTime dataSatelliteTime = paramData.getSatelliteTime();
        if (Duration.between(dataSatelliteTime, satelliteTime).getSeconds() > PARAMID_PARAMDATA_MAP_EXPIRE_TIME) {
            /* 缓存的数据太旧了则舍弃 */
            return null;
        }
        return paramData;
    }

    /**
     * 获取卫星遥测参数数据
     *
     * @param satelliteId 卫星id
     * @param paramId     参数id
     */
    public static BParamData getParamData(Long satelliteId, Long paramId) {
        LocalDateTime satelliteTime = CacheService.getSatelliteTime(satelliteId, true);
        if (ObjectUtil.isNull(satelliteTime)) {
            log.error("获取[{}_{}]遥测参数数据失败！原因：卫星实遥星时为空！", satelliteId, paramId);
            return null;
        }
        return getParamData(satelliteId, paramId, satelliteTime);
    }

    /**
     * 获取卫星遥测参数数据
     *
     * @param satelliteId 卫星id
     * @param paramCode   参数代号
     */
    public static BParamData getParamData(Long satelliteId, String paramCode) {
        ICustomRedisService customRedisService = BaseServiceUtil.getCustomRedisService();
        BParam param = customRedisService.getBParam(satelliteId, paramCode);
        if (ObjectUtil.isNull(param)) {
            log.error("获取[{}_{}]遥测参数数据失败！原因：值为空！", satelliteId, paramCode);
            return null;
        }
        return getParamData(satelliteId, param.getId());
    }

    /**
     * 获取卫星遥测参数工程值
     *
     * @param satelliteId 卫星id
     * @param paramCode   参数代号
     */
    public static Double getParamValue(Long satelliteId, String paramCode) {
        BParamData paramData = getParamData(satelliteId, paramCode);
        if (ObjectUtil.isNull(paramData)) {
            return null;
        }
        return paramData.getParamValue();
    }

    /**
     * 获取卫星遥测参数工程值（严格模式）
     *
     * @param satelliteId 卫星id
     * @param paramCode   参数代号
     */
    public static Double getParamValueStrictly(Long satelliteId, String paramCode) throws ParamDataNullException {
        Double paramValue = getParamValue(satelliteId, paramCode);
        if (ObjectUtil.isNull(paramValue)) {
            throw new ParamDataNullException(satelliteId, paramCode);
        }
        return paramValue;
    }

    /**
     * 建立遥测帧正则匹配模式缓存
     */
    public static void buildFramePatternCache() {
        List<BSatellite> satellites = ServiceUtil.getSatelliteService()
                .lambdaQuery()
                .like(BSatellite::getTelemetryParseConfig, "遥测帧正则")
                .list();

        satellites.forEach(satellite -> {
            String frameRegex = (String) satellite.getTelemetryParseConfig("遥测帧正则", String.class);
            Pattern pattern = Pattern.compile(frameRegex);
            framePatternCache.put(satellite.getId(), pattern);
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
    public static void buildPkgPatternCache() {
        List<BSatellite> satellites = ServiceUtil.getSatelliteService().lambdaQuery()
                .like(BSatellite::getTelemetryParseConfig, "\"处理器类型\":\"SuSatType\"")
                .list();

        satellites.forEach(satellite -> {
            Long satelliteId = satellite.getId();
            List<BPackage> packages = satIdPkgsMap.get(satelliteId);

            StringBuilder regexBuilder = new StringBuilder("00000(.{1})00(");
            for (BPackage pkg : packages) {
                String pkgFlag = pkg.getPkgFlag();
                regexBuilder.append(HexUtil.hex2Bin(pkgFlag)).append("|");
            }
            regexBuilder.deleteCharAt(regexBuilder.length() - 1);
            regexBuilder.append(")11");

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
    public static void buildPkgFlagPkgsCache() {
        pkgFlagPkgsMap = new HashMap<>();
        satIdPkgsMap.forEach((satelliteId, packages) -> {
            packages.forEach(pkg -> {
                String pkgFlag = pkg.getPkgFlag();
                pkgFlagPkgsMap.put(satelliteId + pkgFlag, pkg);
                pkgFlagPkgsMap.put(satelliteId + HexUtil.hex2Bin(pkgFlag), pkg);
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
    public static void buildPkgIdBPackageCache() {
        pkgIdBPackageCache = ServiceUtil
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
        return pkgIdBPackageCache.get(pkgId);
    }

    /**
     * 建立遥测包与遥测参数的缓存
     */
    public static void buildPkgBParamsCache() {
        pkgBParamsCache = ServiceUtil.getParamService()
                .lambdaQuery()
                .isNotNull(BParam::getPkgId)
                .isNotNull(BParam::getBitStart)
                .ne(BParam::getProcId, ProcIdTypeEnum.UNKNOWN.getType())
                .list()
                .stream()
                .collect(Collectors.groupingBy(BParam::getPkgId));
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
    public static void buildSatIdPkgListCache() {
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
    public static void cacheSuSatTypeTelemetryFrame(SuSatTypeTelemetryFrame frame) {
        SuSatTypeTelemetryFrame preFrame = frame.getPreFrame();
        if (preFrame != null) {
            /* 手动中断引用链，避免循环引用 */
            preFrame.setPreFrame(null);
        }
        suSatTypeTelemetryFrameCache.put(frame.getSatelliteId(), frame);
    }

    /**
     * 获取各星遥测帧解析对象缓存
     */
    public static SuSatTypeTelemetryFrame getSuSatTypeTelemetryFrame(Long satelliteId) {
        return suSatTypeTelemetryFrameCache.get(satelliteId);
    }

    /**
     * 缓存各星遥测帧解析对象
     */
    public static void cacheAlnesTypeTelemetryFrame(Boolean isDelay, AlnesTypeTelemetryFrame frame) {
        alnesTypeTelemetryFrameCache.put(frame.getSatelliteId().toString() + isDelay, frame);
    }

    /**
     * 获取各星遥测帧解析对象缓存
     *
     * @param satelliteId 卫星id
     * @param isDelay     true-回放帧 false-实时帧
     */
    public static AlnesTypeTelemetryFrame getAlnesTypeTelemetryFrame(Long satelliteId, Boolean isDelay) {
        return alnesTypeTelemetryFrameCache.get(satelliteId.toString() + isDelay);
    }

    /**
     * 缓存微厘星时重复计数
     */
    public static void cacheAlnesSatelliteTimeCount(Long satelliteId, Boolean isDelay, String satelliteRecord) {
        alnesSatelliteTimeCountCache.put(satelliteId.toString() + isDelay, satelliteRecord);
    }

    /**
     * 获取微厘星时重复计数缓存
     */
    public static String getAlnesSatelliteTimeCount(Long satelliteId, Boolean isDelay) {
        return alnesSatelliteTimeCountCache.get(satelliteId.toString() + isDelay);
    }

    /**
     * 缓存卫星实遥/延遥当前解析星上时间
     */
    public static void cacheSatelliteTime(Long satelliteId, Boolean delayFlag, LocalDateTime satelliteTime) {
        satelliteTimeCache.put(satelliteId.toString() + delayFlag, satelliteTime);
    }

    /**
     * 获取卫星实遥/延遥当前解析星上时间缓存
     */
    public static LocalDateTime getSatelliteTime(Long satelliteId, Boolean delayFlag) {
        return satelliteTimeCache.getIfPresent(satelliteId.toString() + delayFlag);
    }

    /**
     * 建立参数id与参数解析器映射缓存
     */
    public static void buildParamIdProtocolParamCache() {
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

}
