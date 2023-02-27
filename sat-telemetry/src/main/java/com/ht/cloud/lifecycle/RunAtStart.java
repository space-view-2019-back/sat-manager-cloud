package com.ht.cloud.lifecycle;

import cn.hutool.core.collection.CollectionUtil;
import com.alibaba.fastjson.JSON;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Slf4j
@Order(1)
@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private IBPackageService packageService;

    @Autowired
    private IBCurveService curveService;

    @Autowired
    private IBCurvePointService curvePointService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IBThermistorService thermistorService;

    @Autowired
    private IBTemperatureService temperatureService;

    @Autowired
    private IDEnumerateService enumerateService;

    @Autowired
    private IBCustomizedParamService customizedParamService;

    @Autowired
    private IBCustomizedPackageService customizedPackageService;

    @Override
    public void run(ApplicationArguments args) {
        /* 缓存热点数据到Redis */
        this.cacheBSatellites();
        this.cachePkgFlagBPkgMap();
        this.cacheSatellitePkgParamsMap();
        this.cacheParaCodeBParamMap();
        this.cacheCurveCodeBCurveMap();
        this.cacheCurveIdBCurvePointsMap();
        this.cacheThermistor();
        this.cacheTemperatureRules();
        this.cacheFrameExpireTime();
        this.cacheCustomizedParams();
        this.cacheCustomizedPackage();
    }

    /**
     * 缓存key-pkgFlag value-bPkg的Map
     */
    public void cachePkgFlagBPkgMap() {
        Map<Long, List<BPackage>> collect = packageService.list().stream().collect(Collectors.groupingBy(BPackage::getSatelliteId));
        collect.forEach((satelliteId, packageList) -> {
            Map<String, String> pkgCodeBPkgMap = new HashMap<>();
            packageList.forEach(pkg -> {
                pkgCodeBPkgMap.put(pkg.getPkgFlag(), JSON.toJSONString(pkg));
            });
            redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPACKAGE_SATELLITEID_PKGFLAG_BPKG, satelliteId), pkgCodeBPkgMap);
        });
    }

    /**
     * 缓存key-pkgCode value-bParams的Map
     */
    private void cacheSatellitePkgParamsMap() {
        List<BParam> allParams = paramService.list();
        Map<Long, List<BParam>> satelliteIdBParamsMap = allParams.stream().collect(Collectors.groupingBy(BParam::getSatelliteId));
        satelliteIdBParamsMap.forEach((satelliteId, bParams) -> {
            Map<String, String> pkgCodeBParamJsonsMap = new HashMap<>();
            bParams.stream()
                    .collect(Collectors.groupingBy(e -> e.getParaCode().substring(0, 2)))
                    .forEach((pkgCode, pkgParams) -> {
                        pkgCodeBParamJsonsMap.put(pkgCode, JacksonUtil.toJsonString(pkgParams));
                    });
            redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPARAM_SATELLITEID_PKGCODE_BPARAMS, satelliteId), pkgCodeBParamJsonsMap);
        });
    }

    /**
     * 缓存key-paraCode value-bParam的Map
     */
    private void cacheParaCodeBParamMap() {
        /* 查询所有的遥测参数 */
        List<BParam> params = paramService.list();
        /* 查询用户自定义参数并将其转换为BParam */
        this.customizedParamService.list()
                .forEach(customizedParam -> {
                    params.add(BParam.convertBCustomizedParam(customizedParam));
                });

        Map<Long, List<BParam>> satelliteIdBParamsMap = params.stream().collect(Collectors.groupingBy(BParam::getSatelliteId));
        satelliteIdBParamsMap.forEach((satelliteId, bParams) -> {
            Map<String, String> paraCodeBParamMap = new HashMap<>();
            bParams.forEach(param -> {
                paraCodeBParamMap.put(param.getParaCode(), JacksonUtil.toJsonString(param));
            });
            redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPARAM_SATELLITEID_PARACODE_BPARAM, satelliteId), paraCodeBParamMap);
        });
    }

    /**
     * 缓存key-curveCode value-BCurve的Map
     */
    private void cacheCurveCodeBCurveMap() {
        Map<Long, List<BCurve>> collect = curveService.list().stream().collect(Collectors.groupingBy(BCurve::getSatelliteId));
        collect.forEach((satelliteId, bCurves) -> {
            Map<String, String> curveCodeBCurveMap = new HashMap<>();
            bCurves.forEach(curve -> {
                curveCodeBCurveMap.put(curve.getCode(), JacksonUtil.toJsonString(curve));
            });
            redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BCURVE_SATELLITEID_CODE_BCURVE, satelliteId), curveCodeBCurveMap);
        });
    }

    /**
     * 缓存key-curve_id value-BCurvePoints的Map
     */
    private void cacheCurveIdBCurvePointsMap() {
        Map<Long, List<BCurvePoint>> collect = curvePointService.lambdaQuery()
                .orderByAsc(BCurvePoint::getSatelliteId, BCurvePoint::getCurveId, BCurvePoint::getPointX)
                .list().stream().collect(Collectors.groupingBy(BCurvePoint::getSatelliteId));
        collect.forEach((satelliteId, curvePoints) -> {
            Map<String, String> curveIdBCurvePointsMap = new HashMap<>();
            curvePoints.stream().collect(Collectors.groupingBy(BCurvePoint::getCurveId))
                    .forEach((curveId, curvePointList) -> curveIdBCurvePointsMap.put(curveId, JacksonUtil.toJsonString(curvePointList)));
            redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BCURVEPOINT_SATELLITEID_CURVEID_BCURVEPOINTS, satelliteId), curveIdBCurvePointsMap);
        });
    }

    /**
     * key-thermistorId value-BThermistor
     */
    private void cacheThermistor() {
        List<BThermistor> thermistorList = this.thermistorService.list();
        Map<String, String> idBThermistorMap = new HashMap<>();

        for (BThermistor thermistor : thermistorList) {
            idBThermistorMap.put(String.valueOf(thermistor.getId()), JacksonUtil.toJsonString(thermistor));
        }
        this.redisService.hSetAll(RedisGlobalConstant.HASH_SMC_TELEMETRY_BTHERMISTOR_ID_BTHERMISTOR, idBThermistorMap);
    }

    /**
     * key-satelliteId_paramCode value-BTelemetry
     */
    private void cacheTemperatureRules() {
        Map<Long, List<BTemperature>> satelliteIdTemperaturesMap = this.temperatureService.list().stream().collect(Collectors.groupingBy(BTemperature::getSatelliteId));
        satelliteIdTemperaturesMap.forEach((satelliteId, rules) -> {
            Map<String, String> paramCodeRuleMap = new HashMap<>();
            rules.forEach(e -> paramCodeRuleMap.put(e.getParamCode(), JacksonUtil.toJsonString(e)));
            this.redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BSPEC_SATELLITEID_CODE_TEMPERATURE, satelliteId), paramCodeRuleMap);
        });
    }

    /**
     * 缓存b_satellite表中的所有数据,field-satelliteId value-bSatellite对象Json
     */
    public void cacheBSatellites() {
        Map<String, String> satelliteIdBSatelliteMap = new HashMap<>();
        satelliteService.list().forEach(satellite -> {
            satelliteIdBSatelliteMap.put(String.valueOf(satellite.getId()), JacksonUtil.toJsonString(satellite));
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_TELEMETRY_BSATELLITE, satelliteIdBSatelliteMap);
    }

    /**
     * 缓存遥测解析帧去重时间到Redis
     */
    private void cacheFrameExpireTime() {
        List<DEnumerate> enumerates = this.enumerateService.lambdaQuery()
                .eq(DEnumerate::getLabel, "FrameExpireTime")
                .eq(DEnumerate::getStatus, 1)
                .list();
        int frameExpireTime = 600;
        if (CollectionUtil.isNotEmpty(enumerates)) {
            frameExpireTime = Integer.parseInt(enumerates.get(0).getValue());
        }
        ServiceUtil.serviceUtil.redisService.set(RedisGlobalConstant.STRING_SMC_TELEMETRY_FRAME_EXPIRE_TIME, frameExpireTime);
    }

    /**
     * 缓存自定义遥测参数到redis
     */
    public void cacheCustomizedParams() {
        Map<String, String> satIdCustomizedParamsMap = new HashMap<>();
        this.customizedParamService
                .list()
                .stream()
                .collect(Collectors.groupingBy(BCustomizedParam::getSatelliteId))
                .forEach((satId, params) -> {
                    satIdCustomizedParamsMap.put(satId.toString(), JacksonUtil.toJsonString(params));
                });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_TELEMETRY_CUSTOMIZEDPARAMS, satIdCustomizedParamsMap);
    }

    /**
     * 缓存自定义包到redis
     */
    public void cacheCustomizedPackage() {
        Map<String, String> satIdCustomizedPackageMap = new HashMap<>();
        this.customizedPackageService
                .list()
                .stream()
                .forEach((cusPkg) -> {
                    satIdCustomizedPackageMap.put(cusPkg.getId().toString(), JacksonUtil.toJsonString(cusPkg));
                });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_TELEMETRY_CUSTOMIZEDPACKAGE, satIdCustomizedPackageMap);
    }
}
