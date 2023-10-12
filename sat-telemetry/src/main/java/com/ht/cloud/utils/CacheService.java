package com.ht.cloud.utils;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.HexUtil;
import cn.hutool.core.util.ObjectUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.ht.cloud.model.entity.*;
import com.ht.cloud.model.enums.DelayFlagEnum;
import com.ht.cloud.model.enums.ProcIdTypeEnum;
import com.ht.cloud.model.enums.RawValueTypeEnum;
import com.ht.cloud.telemetry.ParamProcessCache;
import com.ht.cloud.telemetry.frame.RegularTelemetryFrame;
import com.ht.cloud.telemetry.param.ProtocolParam;
import com.ht.cloud.telemetry.param.factory.CustomizedParamDataFactory;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;

import java.sql.Timestamp;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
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
@Order(2)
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
    private static Map<CombineCacheKey, BParam> paramCodeBParamCache;

    /**
     * 遥测参数代号与遥测参数映射缓存
     * key-paramId
     * value-BParam
     */
    private static Map<Long, BParam> paramIdBParamCache;

    /* ++++++++++++++++++++++++++++++++++BPackage相关缓存++++++++++++++++++++++++++++++++++ */

    /**
     * 遥测包匹配模式缓存
     * key-satelliteId
     * value-Pattern
     */
    private static Map<Long, Pattern> alnesPkgPatternCache;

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
    private static Map<CombineCacheKey, BPackage> pkgFlagPkgsMap;

    /**
     * 遥测包基础数据缓存
     * key-satelliteId+pkgFlagByte
     * value-BPackage
     */
    private static Map<CombineCacheKey, BPackage> pkgFlagBytesPkgsMap;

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
    private static Map<Long, BParam[]> pkgBParamsCache;

    /* ++++++++++++++++++++++++++++++++++曲线表解析相关缓存++++++++++++++++++++++++++++++++++ */
    /**
     * 曲线表缓存
     * key-satelliteId+curveCode
     * value-BCurve
     */
    private static Map<CombineCacheKey, BCurve> codeBCurveCache;

    /**
     * 曲线点表缓存
     * key-satelliteId+curveId
     * value-List<BCurvePoint>
     */
    private static Map<CombineCacheKey, List<BCurvePoint>> curveIdBCurvePointsCache;

    /**
     * 温度表缓存
     * key-satelliteId+paramCode
     * value-BTemperature
     */
    private static Map<CombineCacheKey, BTemperature> paramCodeBTemperatureCache;

    /**
     * 热敏电阻表缓存
     * key-thermistorId
     * value-BThermistor
     */
    private static Map<Long, BThermistor> idBThermistorCache;

    /* ++++++++++++++++++++++++++++++++++RegularTelemetryFrame解析相关缓存++++++++++++++++++++++++++++++++++ */
    /**
     * 遥测参数解析映射存储
     * key-参数id
     * value-CaffeineCache<rawValue,ParamProcessCache>
     * 单星内存占用约50MB
     */
    private static Cache<ParamProcessCacheKey, ParamProcessCache> ParamProcessCacheMap = Caffeine.newBuilder().expireAfterAccess(Duration.ofDays(1)).build();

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
    private static Cache<Long, Cache<BytesWrapper, Integer>> satelliteIdFrameCacheMap = Caffeine.newBuilder().build();

    /**
     * 遥测参数数据缓存（用于组装自定义遥测参数）
     * key-paramId_delayFlag
     * value-BParamData
     */
    private static Map<CombineCacheKey, BParamData> paramIdParamDataMap = new ConcurrentHashMap<>();

    /**
     * 卫星实遥/延遥当前解析星上时间缓存
     * key-satelliteId+delayFlag
     * value-SatelliteTime
     */
    private static Cache<CombineCacheKey, Timestamp> satelliteTimeCache = Caffeine.newBuilder().expireAfterWrite(Duration.ofMinutes(10)).build();

    /**
     * 微厘卫星实遥/延遥当前解析星上时间缓存
     * key-satelliteId+delayFlag+satelliteTime
     * value-count
     */
    private static Cache<String, AtomicInteger> alnesSatelliteTimeCache = Caffeine.newBuilder().expireAfterAccess(Duration.ofSeconds(5)).build();

    /**
     * 卫星遥测帧解析对象缓存
     * key-satelliteId
     * value-RegularTelemetryFrame
     */
    private static Map<Long, RegularTelemetryFrame> RegularTelemetryFrameCache = new ConcurrentHashMap<>();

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

    /* ++++++++++++++++++++++++++++++++++健康判读相关缓存++++++++++++++++++++++++++++++++++ */
    /**
     * 遥测参数对应的判读规则
     * key-paramId
     * value-判读规则List
     */
    private static Map<Long, List<BParamRule>> paramIdParamRulesCache;

    /**
     * 规则id对应的判读规则
     * key-paramId
     * value-判读规则
     */
    private static Map<Long, BParamRule> idParamRuleCache;

    /**
     * 历史遥测参数值缓存
     * key-paramId
     * value-BParamData
     */
    private static Map<Long, BParamData> preParamDataCache = new ConcurrentHashMap<>();

    /**
     * 当前遥测参数值缓存
     * key-paramId
     * value-BParamData
     */
    private static Map<Long, BParamData> currentParamDataCache = new ConcurrentHashMap<>();

    /* ++++++++++++++++++++++++++++++++++测控圈次相关缓存++++++++++++++++++++++++++++++++++ */
    /**
     * 测控圈次的遥测帧缓存，默认20分钟无人访问则过期
     * key-taskId
     * value-遥测帧缓存
     */
    private static Cache<Long, List<BFrameData>> taskIdFrameDataListCache = Caffeine.newBuilder().expireAfterAccess(Duration.ofMinutes(20)).build();

    /**
     * 缓存是否建立完毕
     */
    private static CountDownLatch initCountDownLatch = new CountDownLatch(1);

    static {
        new Thread(() -> {
            /* 等待ServiceUtil初始化完毕 */
            log.info("========遥测解析微服务热点数据开始创建...==========");
            buildSatelliteCache();
            buildSatIdPkgListCache();
            buildPkgFlagPkgsCache();
            buildAlnesPkgPatternCache();
            buildPkgIdBPackageCache();
            buildPkgBParamsCache();
            buildCodeBCurveCache();
            buildCurveIdBCurvePointsCache();
            buildTemperatureCache();
            buildIdThermistorCache();
            buildParamCodeBParamCache();
            buildParamIdBParamCache();
            buildParamIdProtocolParamCache();
            buildSatIdCustomizedPackagesCache();
            buildSatIdCustomizedParamsCache();
            buildParamIdCustomizedParamDataFactoryCache();
            buildParamIdRulesCache();
            buildIdParamRuleCache();
            log.info("========遥测解析微服务热点数据创建完毕==========");
            initCountDownLatch.countDown();
        }).start();
    }

    /**
     * 等待缓存数据建立完毕
     */
    public static void checkReady() {
        ThreadUtil.safeAwait(initCountDownLatch);
    }

    /**
     * 建立satelliteID+paramCode-bParam映射缓存
     */
    private static void buildParamCodeBParamCache() {
        paramCodeBParamCache = ServiceUtil.getParamService()
                .list()
                .stream()
                .collect(Collectors.toMap(e -> new CombineCacheKey(e.getSatelliteId(), e.getParaCode()), e -> e));
        log.info("========satelliteID+paramCode-bParam映射创建完毕...==========");
    }

    /**
     * 获取遥测参数配置
     */
    public static BParam getBParam(Long satelliteId, String paraCode) {
        return paramCodeBParamCache.get(new CombineCacheKey(satelliteId, paraCode));
    }

    /**
     * 建立paramId-bParam映射缓存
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
    public static void cacheParamData(Long paramId, DelayFlagEnum delayFlagEnum, BParamData paramData) {
        paramIdParamDataMap.put(new CombineCacheKey(paramId, delayFlagEnum), paramData);
    }

    /**
     * 获取卫星遥测参数数据缓存
     *
     * @param paramId 参数id
     */
    public static BParamData getParamData(Long paramId, DelayFlagEnum delayFlagEnum) {
        return paramIdParamDataMap.get(new CombineCacheKey(paramId, delayFlagEnum));
    }

    /**
     * 获取遥测参数工程值
     *
     * @param paramId 参数id
     */
    public static Double getParamValue(Long paramId, DelayFlagEnum delayFlagEnum) {
        BParamData paramData = getParamData(paramId, delayFlagEnum);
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
    public static Double getParamValue(Long satelliteId, String paramCode, DelayFlagEnum delayFlagEnum) {
        return getParamValue(getBParam(satelliteId, paramCode).getId(), delayFlagEnum);
    }

    /**
     * 判断遥测帧是否重复
     */
    public static Boolean isFrameExist(Long satelliteId, byte[] frame) {
        Cache<BytesWrapper, Integer> frameCacheMap = satelliteIdFrameCacheMap.getIfPresent(satelliteId);
        if (ObjectUtil.isNull(frameCacheMap)) {
            return false;
        }
        return ObjectUtil.isNotNull(frameCacheMap.getIfPresent(new BytesWrapper(frame)));
    }

    public static void recordFrame(Long satelliteId, byte[] frame) {
        Cache<BytesWrapper, Integer> frameCacheMap = satelliteIdFrameCacheMap.getIfPresent(satelliteId);
        /* 先判断对应卫星是否存在帧缓存Map */
        if (ObjectUtil.isNull(frameCacheMap)) {
            frameCacheMap = Caffeine
                    .newBuilder()
                    .maximumSize(256)
                    .build();
            satelliteIdFrameCacheMap.put(satelliteId, frameCacheMap);
        }
        /* 将源码值与工程值映射关系置入缓存 */
        frameCacheMap.put(new BytesWrapper(frame), 1);
    }

    /**
     * 缓存参数解析映射
     */
    public static void putParamProcessCache(Long paramId, byte[] unmaskedRawValue, String rawValue, Double paramValue, String paramValueDetail) {
        ParamProcessCacheMap.put(new ParamProcessCacheKey(paramId, unmaskedRawValue), new ParamProcessCache(rawValue, paramValue, paramValueDetail));
    }

    /**
     * 获取参数解析缓存
     *
     * @param paramId  参数id
     * @param rawValue 源码值
     */
    public static ParamProcessCache getParamProcessCache(Long paramId, byte[] rawValue) {
        return ParamProcessCacheMap.getIfPresent(new ParamProcessCacheKey(paramId, rawValue));
    }

    /**
     * 建立遥测包基础数据缓存
     */
    private static void buildPkgFlagPkgsCache() {
        pkgFlagPkgsMap = new HashMap<>();
        pkgFlagBytesPkgsMap = new HashMap<>();
        satIdPkgsMap.forEach((satelliteId, packages) -> {
            packages.forEach(pkg -> {
                String pkgFlag = pkg.getPkgFlag();
                pkgFlagPkgsMap.put(new CombineCacheKey(satelliteId, pkgFlag), pkg);
                pkgFlagBytesPkgsMap.put(new CombineCacheKey(satelliteId, HexUtil.hexToInt(pkgFlag)), pkg);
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
        return pkgFlagPkgsMap.get(new CombineCacheKey(satelliteId, pkgCode));
    }

    /**
     * 获取遥测包基础数据缓存
     *
     * @param satelliteId 卫星id
     * @param pkgCode     遥测包标识
     */
    public static BPackage getBPackage(Long satelliteId, byte pkgCode) {
        return pkgFlagBytesPkgsMap.get(new CombineCacheKey(satelliteId, pkgCode & 0xFF));
    }

    /**
     * 获取遥测包基础数据缓存
     *
     * @param satelliteId 卫星id
     * @param pkgCode     遥测包标识
     */
    public static BPackage getBPackage(Long satelliteId, byte[] pkgCode) {
        return pkgFlagBytesPkgsMap.get(new CombineCacheKey(satelliteId, ByteUtil.toInt(pkgCode)));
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
     * 构建微厘遥测包匹配正则缓存
     */
    private static void buildAlnesPkgPatternCache() {
        List<BSatellite> satellites = ServiceUtil.getSatelliteService().lambdaQuery()
                .eq(BSatellite::getFrameType, BSatellite.FrameTypeEnum.ALNES)
                .list();
        alnesPkgPatternCache = new HashMap<>();
        satellites.forEach(satellite -> {
            Long satelliteId = satellite.getId();
            List<BPackage> packages = satIdPkgsMap.get(satelliteId);
            StringBuilder regexBuilder = new StringBuilder();
            for (BPackage pkg : packages) {
                regexBuilder.append(String.format("(%s%s)", pkg.getPkgFlag(), com.ht.cloud.utils.HexUtil.toFixedLengthHexString(pkg.getPkgLen(), 4)))
                        .append("[0-9A-F]{").append(pkg.getPkgLen() * 2 - pkg.getPkgFlag().length() - 4).append("}")
                        .append("|");
            }
            regexBuilder.deleteCharAt(regexBuilder.length() - 1);
            Pattern pattern = Pattern.compile(regexBuilder.toString());
            alnesPkgPatternCache.put(satelliteId, pattern);
        });
        log.info("========AlnesPkgPatternCache映射创建完毕...==========");
    }

    /**
     * 获取微厘遥测包匹配正则缓存
     *
     * @param satelliteId 卫星id
     */
    public static Pattern getAlnesPkgPattern(Long satelliteId) {
        return alnesPkgPatternCache.get(satelliteId);
    }

    /**
     * 建立遥测包与遥测参数的缓存（仅用于遥测解析，因为会过滤掉解析规则错误的参数）
     */
    private static final String CURVE_REGEX = "^Q\\d{3}$";
    private static final String DESCRIPTION_REGEX = "(\\d+)-([^|]+)";

    private static void buildPkgBParamsCache() {
        Map<Long, List<BParam>> pkgIdParamsMap = ServiceUtil.getParamService()
                .lambdaQuery()
                .ne(BParam::getProcId, ProcIdTypeEnum.UNKNOWN.getType())
                .isNotNull(BParam::getPkgId)
                .isNotNull(BParam::getParaOffset)
                .isNotNull(BParam::getParaLen)
                .isNotNull(BParam::getParaMask)
                .list()
                .stream()
                .collect(Collectors.groupingBy(BParam::getPkgId));

        Iterator<Map.Entry<Long, List<BParam>>> pkgBParamsCacheIterator = pkgIdParamsMap.entrySet().iterator();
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
                String paraCode = param.getParaCode();
                Long satelliteId = param.getSatelliteId();
                String paraMask = param.getParaMask();
                String procDesc = param.getProcDesc();
                /* 移除字节超出包长度的遥测参数 */
                if (paraOffset + paraLen > (pkgLen + 1)) {
                    log.info("卫星[{}]中参数[{}]错误，包长度:[{}]，paraOffset:[{}]，paraLen:[{}]，已移除！",
                            satelliteId, paraCode, pkgLen, paraOffset, paraLen);
                    iterator.remove();
                    continue;
                }
                /* 移除掩码值错误与移除掩码值为0的遥测参数 */
                if (StrUtil.isEmpty(paraMask) || param.getBitStart() == null || param.getBitStart() == -1) {
                    log.info("卫星[{}]中参数[{}]错误，掩码值[{}]错误，已移除！",
                            satelliteId, paraCode, paraMask);
                    iterator.remove();
                    continue;
                }
                /* 修正掩码值 */
                Boolean valid = fixParamMask(iterator, param);
                if (!valid) {
                    continue;
                }
                /* 修正解析规则 */
                valid = fixProcId(iterator, param);
                if (!valid) {
                    continue;
                }
                /* 生成descriptionMap，若发现错误的描述类型说明则一同修正 */
                ProcIdTypeEnum procId = param.getProcId(); // 使用修正后的procId
                if (procId == ProcIdTypeEnum.DESCRIPTION && RegexUtil.test(procDesc, DESCRIPTION_REGEX)) {
                    HashMap<Long, String> descriptionMap = new HashMap<>();
                    String[] splitProcDesc = procDesc.split("\\|"); // 根据|将每种描述分隔开
                    for (String procDescTemp : splitProcDesc) {
                        String[] split = procDescTemp.split("-");
                        try {
                            descriptionMap.put(Long.parseLong(split[0]), split[1]);
                        } catch (Exception e) {
                            // “描述类型“描述错误，报错并修正，用于处理"51表示阳极电流判读延时设置成功"缺少中间"-"类型错误
                            log.info("卫星[{}]中参数[{}]协议描述错误，解析方式[{}]，解析描述[{}]，已将协议描述修正！", satelliteId, paraCode, procDesc, procId.getDesc());
                            final String regex = "(\\d+)(.*)"; // 匹配数字作为键，后面的所有字符作为值
                            Matcher matcher = RegexUtil.getMatcher(regex, procDescTemp);
                            if (matcher.find()) {
                                // 提取匹配到的键和值
                                descriptionMap.put(Long.parseLong(matcher.group(1)), matcher.group(2).trim());
                            }
                        }
                    }
                    param.setDescriptionMap(descriptionMap);
                }
            }
        }

        pkgBParamsCache = pkgIdParamsMap.entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> entry.getValue().toArray(new BParam[0])
                ));
        log.info("========pkgId-bParams映射创建完毕...==========");
    }

    /**
     * 修复掩码值
     */
    private static Boolean fixParamMask(Iterator<BParam> iterator, BParam param) {
        String paraMask = param.getParaMask();
        Integer paraLen = param.getParaLen();
        Long satelliteId = param.getSatelliteId();
        String paraCode = param.getParaCode();
        Integer paraOffset = param.getParaOffset();

        paraMask = paraMask.replace("0x", "");
        /* 如果全为0，剔除 */
        if (StrUtil.isAllCharsEqual(paraMask, '0')) {
            iterator.remove();
            return false;
        }
        /* 修复掩码值长度 */
        int paraMaskLen = paraMask.length();
        int paramHexLen = paraLen << 1;
        if (paraMaskLen < paramHexLen) {
            // 如果是奇数个掩码补充偶数
            paraMask = StrUtil.padPre(paraMask, paramHexLen, '0');
            log.info("卫星[{}]中参数[{}]错误，掩码值[{}]为奇数个，已补0！", satelliteId, paraCode, paraMask);
            param.setParaMask("0x" + paraMask);
        } else if (paraMaskLen > paramHexLen) {
            log.info("卫星[{}]中参数[{}]错误，掩码值[{}]长度超过参数字节长度，已移除！", satelliteId, paraCode, paraMask);
            iterator.remove();
            return false;
        }
        /* 缩减不必要掩码值 */
        boolean fix = false;
        String fixedParamMask = paraMask;
        // 计算头部连续00个股
        Matcher headMatcher = RegexUtil.getMatcher("^(0+)", paraMask);
        if (headMatcher.find()) {
            int headerZeroByteCount = headMatcher.group().length() >> 1;
            if (headerZeroByteCount > 0) {
                fixedParamMask = fixedParamMask.substring(headerZeroByteCount << 1);
                param.setParaOffset(paraOffset + headerZeroByteCount);
                param.setParaLen(fixedParamMask.length() >> 1);
                fix = true;
            }
        }
        // 计算尾部连续00个股
        Matcher tailMatcher = RegexUtil.getMatcher("(0+)$", paraMask);
        if (tailMatcher.find()) {
            int tailZeroByteCount = tailMatcher.group().length() >> 1;
            if (tailZeroByteCount > 0) {
                fixedParamMask = fixedParamMask.substring(0, fixedParamMask.length() - (tailZeroByteCount << 1));
                param.setParaLen(fixedParamMask.length() >> 1);
                fix = true;
            }
        }
        if (fix) {
            param.setParaMask("0x" + fixedParamMask);
            log.info("卫星[{}]中参数[{}]进行优化，掩码值[{}]，paramOffset[{}]，paramLen[{}]，修正后掩码值[{}]，paramOffset[{}],paramLen[{}]",
                    satelliteId, paraCode, "0x" + paraMask, paraOffset, paraLen, fixedParamMask, param.getParaOffset(), param.getParaLen());
        }
        return true;
    }

    /**
     * 修复遥测解析参数的procId
     */
    private static Boolean fixProcId(Iterator<BParam> iterator, BParam param) {
        String paraCode = param.getParaCode();
        Long satelliteId = param.getSatelliteId();
        ProcIdTypeEnum procId = param.getProcId();
        RawValueTypeEnum rawValueType = param.getRawValueType();
        String procDesc = StrUtil.deleteWhitespace(param.getProcDesc());
        Integer paraLen = param.getParaLen();

        if (RegexUtil.test(procDesc, DESCRIPTION_REGEX) && procId != ProcIdTypeEnum.DESCRIPTION) {
            // 如果是解析类型描述为“描述类型模式”，直接修正其解析协议为描述
            log.info("卫星[{}]中参数[{}]协议规则错误，源码值类型[{}]，解析描述[{}]，原解析方式[{}]，修正后解析方式[{}]！",
                    satelliteId, paraCode, rawValueType.getDesc(), procDesc, procId.getDesc(), ProcIdTypeEnum.DESCRIPTION.getDesc());
            param.setProcId(ProcIdTypeEnum.DESCRIPTION);
            return true;
        }

        /* 描述类型为曲线 */
        if (RegexUtil.test(procDesc, CURVE_REGEX)) {
            if (procId == ProcIdTypeEnum.COMPLEMENT) {
                // 如果解析类型为补码，直接修正为补码曲线
                log.info("卫星[{}]中参数[{}]协议规则错误，源码值类型[{}]，解析描述[{}]，原解析方式[{}]，修正后解析方式[{}]！",
                        satelliteId, paraCode, rawValueType.getDesc(), procDesc, procId.getDesc(), ProcIdTypeEnum.COMPLEMENT_CURVE.getDesc());
                param.setProcId(ProcIdTypeEnum.COMPLEMENT_CURVE);
                return true;
            } else if (procId != ProcIdTypeEnum.CURVE && procId != ProcIdTypeEnum.COMPLEMENT_CURVE) {
                // 其他直接修正为曲线类型
                log.info("卫星[{}]中参数[{}]协议规则错误，源码值类型[{}]，解析描述[{}]，原解析方式[{}]，修正后解析方式[{}]！",
                        satelliteId, paraCode, rawValueType.getDesc(), procDesc, procId.getDesc(), ProcIdTypeEnum.CURVE.getDesc());
                param.setProcId(ProcIdTypeEnum.CURVE);
                return true;
            }
        }

        switch (procId) {
            case UNSIGNED_INT:
            case COMPLEMENT:
            case TEMPERATURE:
            case ASCII:
            case DESCRIPTION: {
                // do nothing...
                return true;
            }
            case FLOAT: {
                if (RegexUtil.test(procDesc, CURVE_REGEX)) {
                    log.info("卫星[{}]中参数[{}]协议规则错误，源码值类型[{}]，解析描述[{}]，原解析方式[{}]，修正后解析方式[{}]！",
                            satelliteId, paraCode, rawValueType.getDesc(), procDesc, procId.getDesc(), ProcIdTypeEnum.CURVE.getDesc());
                    param.setProcId(ProcIdTypeEnum.CURVE);
                    return true;
                } else if (paraLen != 4) {
                    log.info("卫星[{}]中参数[{}]协议规则错误，源码值长度[{}]，解析方式[{}]，已移除！",
                            satelliteId, paraCode, paraLen, procId.getDesc());
                    iterator.remove();
                    return false;
                }
                return true;
            }
            case DOUBLE: {
                if (paraLen == 4) {
                    log.info("卫星[{}]中参数[{}]协议规则错误，字节长度[{}]，原解析方式[{}]，修正后解析方式[{}]！",
                            satelliteId, paraCode, paraLen, procId.getDesc(), ProcIdTypeEnum.FLOAT.getDesc());
                    param.setProcId(ProcIdTypeEnum.FLOAT);
                    return true;
                } else if (paraLen != 8) {
                    log.info("卫星[{}]中参数[{}]协议规则错误，源码值长度[{}]，解析方式[{}]，已移除！",
                            satelliteId, paraCode, paraLen, procId.getDesc());
                    iterator.remove();
                    return false;
                }
                return true;
            }
            case CURVE:
            case COMPLEMENT_CURVE: {
                if (StrUtil.isBlank(procDesc)) {
                    log.info("卫星[{}]中参数[{}]协议规则错误，解析方式[{}]，解析描述[{}]，已移除！",
                            satelliteId, paraCode, procId.getDesc(), procDesc);
                    iterator.remove();
                    return false;
                }
                return true;
            }
        }
        return true;
    }

    /**
     * 获取遥测包对应的遥测参数列表
     */
    public static BParam[] getPkgBParams(Long pkgId) {
        return pkgBParamsCache.get(pkgId);
    }

    /**
     * 缓存key-satelliteid_curveCode value-BCurve的Map
     */
    private static void buildCodeBCurveCache() {
        codeBCurveCache = new HashMap<>();
        ServiceUtil.getCurveService()
                .list()
                .stream()
                .collect(Collectors.groupingBy(BCurve::getSatelliteId))
                .forEach((satelliteId, curves) -> {
                    curves.forEach(curve -> codeBCurveCache.put(new CombineCacheKey(satelliteId, curve.getCode()), curve));
                });
    }

    /**
     * 获取BCurve缓存
     */
    public static BCurve getCurve(Long satelliteId, String curveCode) {
        return codeBCurveCache.get(new CombineCacheKey(satelliteId, curveCode));
    }

    /**
     * 缓存key-curve_id value-BCurvePoints的Map
     */
    private static void buildCurveIdBCurvePointsCache() {
        curveIdBCurvePointsCache = new HashMap<>();
        /* 聚合所有星的曲线点，再将每颗星的曲线点按照curveId进行再次分组 */
        ServiceUtil.getCurvePointService()
                .lambdaQuery()
                .orderByAsc(BCurvePoint::getSatelliteId, BCurvePoint::getCurveId, BCurvePoint::getPointX)
                .list()
                .stream()
                .collect(Collectors.groupingBy(BCurvePoint::getSatelliteId))
                .forEach((satelliteId, curvePoints) -> {
                    curvePoints.stream()
                            .collect(Collectors.groupingBy(BCurvePoint::getCurveId))
                            .forEach((curveId, curvePointList) -> curveIdBCurvePointsCache.put(new CombineCacheKey(satelliteId, curveId), curvePointList));
                });
    }

    /**
     * 获取BCurvePoints缓存
     */
    public static List<BCurvePoint> getCurvePoints(Long satelliteId, String curveId) {
        return curveIdBCurvePointsCache.get(new CombineCacheKey(satelliteId, curveId));
    }

    /**
     * key-satelliteId_paramCode value-BTemperature
     */
    private static void buildTemperatureCache() {
        paramCodeBTemperatureCache = new HashMap<>();
        ServiceUtil.getTemperatureService()
                .list()
                .stream()
                .collect(Collectors.groupingBy(BTemperature::getSatelliteId))
                .forEach((satelliteId, rules) -> {
                    rules.forEach(e -> paramCodeBTemperatureCache.put(new CombineCacheKey(satelliteId, e.getParamCode()), e));
                });
    }

    /**
     * 获取BTemperature缓存
     */
    public static BTemperature getTemperature(Long satelliteId, String paramCode) {
        return paramCodeBTemperatureCache.get(new CombineCacheKey(satelliteId, paramCode));
    }

    /**
     * key-thermistorId value-BThermistor
     */
    private static void buildIdThermistorCache() {
        idBThermistorCache = new HashMap<>();
        ServiceUtil.getThermistorService()
                .list()
                .forEach(e -> idBThermistorCache.put(e.getId(), e));
    }

    /**
     * 获取BThermistor缓存
     */
    public static BThermistor getThermistor(Long thermistorId) {
        return idBThermistorCache.get(thermistorId);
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
    public static void cacheAlnesSatelliteTime(Long satelliteId, DelayFlagEnum delayFlagEnum, Timestamp satelliteTime) {
        String key = satelliteId.toString() + delayFlagEnum + satelliteTime;
        AtomicInteger counter = alnesSatelliteTimeCache.getIfPresent(key);
        if (counter == null) {
            alnesSatelliteTimeCache.put(key, new AtomicInteger(1));
        } else {
            counter.incrementAndGet();
            alnesSatelliteTimeCache.put(key, counter);
        }
    }

    /**
     * 获取微厘卫星实遥/延遥当前解析星上时间
     */
    public static Timestamp getAlnesSatelliteTime(Long satelliteId, DelayFlagEnum delayFlagEnum, Timestamp satelliteTime) {
        AtomicInteger counter = alnesSatelliteTimeCache.getIfPresent(satelliteId.toString() + delayFlagEnum + satelliteTime);
        return DateUtil.plusMilliseconds(satelliteTime, counter.get());
    }

    /**
     * 缓存卫星实遥/延遥当前解析星上时间
     */
    public static void cacheSatelliteTime(Long satelliteId, DelayFlagEnum delayFlagEnum, Timestamp satelliteTime) {
        satelliteTimeCache.put(new CombineCacheKey(satelliteId, delayFlagEnum), satelliteTime);
    }

    /**
     * 获取卫星实遥/延遥当前解析星上时间缓存
     */
    public static Timestamp getSatelliteTime(Long satelliteId, DelayFlagEnum delayFlag) {
        return satelliteTimeCache.getIfPresent(new CombineCacheKey(satelliteId, delayFlag));
    }

    /**
     * 建立参数id与参数解析器映射缓存（使用修正后的遥测参数）
     */
    private static void buildParamIdProtocolParamCache() {
        paramIdProtocolParamMap = new HashMap<>();
        pkgBParamsCache.forEach((pkgId, params) -> {
            for (BParam param : params) {
                paramIdProtocolParamMap.put(param.getId(), ProtocolParam.make(param));
            }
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

    /* ++++++++++++++++++++++++++++++++++++++++++++++++++健康判读缓存++++++++++++++++++++++++++++++++++++++++++++++++++ */

    /**
     * 缓存所有参数的rule，key-paramId value-bParamRuleJsons
     */
    public static void buildParamIdRulesCache() {
        List<Long> associatedIds = new ArrayList<>();
        List<BParamRule> paramRules = ServiceUtil.getParamRuleService()
                .lambdaQuery()
                .eq(BParamRule::getStatus, true)
                .list();

        paramRules.forEach(paramRule -> {
            String associateIds = paramRule.getAssociateRuleId();
            if (StrUtil.isNotEmpty(associateIds)) {
                String[] associateId = associateIds.replaceAll(" ", "").split(",");
                for (String s : associateId) {
                    associatedIds.add(Long.valueOf(s));
                }
            }
        });

        // 获取已被其他规则关联的规则,并去除
        if (CollectionUtil.isNotEmpty(associatedIds)) {
            List<BParamRule> associatedRules = ServiceUtil.getParamRuleService()
                    .lambdaQuery()
                    .in(BParamRule::getId, associatedIds)
                    .list();
            paramRules.removeAll(associatedRules);
        }

        paramIdParamRulesCache = paramRules.stream().collect(Collectors.groupingBy(BParamRule::getParamId));
    }

    /**
     * 获取遥测参数判读规则
     */
    public static List<BParamRule> getParamRules(Long paramId) {
        return paramIdParamRulesCache.get(paramId);
    }

    /**
     * 缓存所有参数的rule，key-ruleId value-bParamRuleJsons
     */
    public static void buildIdParamRuleCache() {
        idParamRuleCache = ServiceUtil.getParamRuleService()
                .lambdaQuery()
                .eq(BParamRule::getStatus, true)
                .list()
                .stream()
                .collect(Collectors.toMap(BParamRule::getId, rule -> rule));
    }

    /**
     * 获取遥测参数判读规则
     */
    public static BParamRule getParamRule(Long id) {
        return idParamRuleCache.get(id);
    }

    /**
     * 缓存测控圈次遥测帧
     *
     * @param taskId        测控圈次id
     * @param frameDataList 遥测帧List
     */
    public static void cacheTaskFrameDataList(Long taskId, List<BFrameData> frameDataList) {
        taskIdFrameDataListCache.put(taskId, frameDataList);
    }

    /**
     * 追加测控圈次遥测帧
     *
     * @param taskId    测控圈次id
     * @param frameData 遥测帧
     */
    public static void appendTaskFrameData(Long taskId, BFrameData frameData) {
        List<BFrameData> taskFrameDataList = getTaskFrameDataList(taskId);
        if (taskFrameDataList == null) {
            taskFrameDataList = new ArrayList<>();
            taskIdFrameDataListCache.put(taskId, taskFrameDataList);
        }
        taskFrameDataList.add(frameData);
    }

    /**
     * 取出测控圈次遥测帧
     *
     * @param taskId 测控圈次id
     */
    public static List<BFrameData> getTaskFrameDataList(Long taskId) {
        return taskIdFrameDataListCache.getIfPresent(taskId);
    }

    /**
     * 获取历史遥测参数
     *
     * @param paramId 参数id
     */
    public static BParamData getPreParamData(long paramId) {
        return preParamDataCache.get(paramId);
    }

    /**
     * 缓存历史遥测参数
     *
     * @param paramDataList 遥测参数
     */
    public static void cacheCurrentParamData(List<BParamData> paramDataList) {
        paramDataList.forEach(paramData -> {
            Long paramId = paramData.getParamId();
            // 缓存历史值
            BParamData currentParamData = getCurrentParamData(paramId);
            if (currentParamData != null) {
                preParamDataCache.put(paramId, currentParamData);
            }
            // 缓存新进值
            currentParamDataCache.put(paramId, paramData);
        });
    }

    /**
     * 获取历史遥测参数
     *
     * @param paramId 参数id
     */
    public static BParamData getCurrentParamData(long paramId) {
        return currentParamDataCache.get(paramId);
    }

    @Data
    @AllArgsConstructor
    public static class CombineCacheKey {
        private Object key1;
        private Object key2;
    }

    /**
     * 自定义byte[]包装类，重写hashCode和equals方法
     */
    static class BytesWrapper {
        private final byte[] bytes;

        public BytesWrapper(byte[] bytes) {
            this.bytes = bytes;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            BytesWrapper that = (BytesWrapper) o;
            return Arrays.equals(bytes, that.bytes);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(bytes);
        }
    }


    @AllArgsConstructor
    static class ParamProcessCacheKey {
        private final Long paramId;
        private final byte[] bytes;

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;  // 自身对比
            if (o == null || getClass() != o.getClass()) return false;  // 类型和空值检查
            ParamProcessCacheKey that = (ParamProcessCacheKey) o;
            return Objects.equals(paramId, that.paramId) &&  // Long类型比较
                    Arrays.equals(bytes, that.bytes);  // byte数组比较
        }

        @Override
        public int hashCode() {
            int result = Objects.hash(paramId);  // Long类型的哈希码
            result = 31 * result + Arrays.hashCode(bytes);  // byte数组的哈希码，然后与之前的结果组合
            return result;
        }
    }
}
