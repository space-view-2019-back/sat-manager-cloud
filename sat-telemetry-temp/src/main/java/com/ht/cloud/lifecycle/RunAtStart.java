package com.ht.cloud.lifecycle;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.alibaba.fastjson.JSON;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BCurve;
import com.ht.cloud.entity.BCurvePoint;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BSpec;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBCurvePointService;
import com.ht.cloud.service.IBCurveService;
import com.ht.cloud.service.IBFrameDataService;
import com.ht.cloud.service.IBPackageService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBSpecService;
import com.ht.cloud.service.IBTelemetryFormatService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.TempFrameDataService;
import com.ht.cloud.utils.JacksonUtil;

import lombok.extern.slf4j.Slf4j;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-07-03
 **/

@Slf4j
@Component
public class RunAtStart implements ApplicationRunner {
    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBTelemetryFormatService telemetryFormatService;

    @Autowired
    private IBParamService paramService;

    @Autowired
    private IBPackageService packageService;

    @Autowired
    private IBCurveService curveService;

    @Autowired
    private IBCurvePointService curvePointService;

    @Autowired
    private IBSpecService specService;

    @Autowired
    private IBFrameDataService frameDataService;

    @Autowired
    private IBSatelliteService satelliteService;
    
    @Autowired
    private TempFrameDataService tempFrameDataService;

    @Override
    public void run(ApplicationArguments args) {

        /* 缓存热点数据到Redis */
        this.cacheBSatellites();
        this.cacheBTelemetryFormats();
        this.cachePkgFlagBPkgMap();
        this.cacheSatelliteIdBParamListMap();
        this.cacheParaCodeBParamMap();
        this.cacheCurveCodeBCurveMap();
        this.cacheCurveIdBCurvePointsMap();
        this.cacheSpecCodeBSpecMap();
        
        CachedThreadPoolSingleton.getInstance().execute(()->{
            /* 为pg库b_frame_data表创建分区 */
            this.partitionBFrameDataTable();
            tempFrameDataService.queryPgDataInsertToTD(0);
        });
    }

    /**
     * 为pg库b_frame_data表创建分区
     */
    public void partitionBFrameDataTable() {
        satelliteService.list().forEach(sat -> {
            frameDataService.createSatelliteIdListPartitionTable(sat.getId());
        });
    }

    /**
     * 缓存b_telemetry_format表中的所有数据,key为卫星id
     */
    public void cacheBTelemetryFormats() {
        Map<String, String> satelliteIdBTelemetryFormatMap = new HashMap<>();
        telemetryFormatService.list().forEach(telemetryFormat -> {
            satelliteIdBTelemetryFormatMap.put(String.valueOf(telemetryFormat.getSatelliteId()), JacksonUtil.toJsonString(telemetryFormat));
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_TELEMETRY_BTELEMETRYFORMAT, satelliteIdBTelemetryFormatMap);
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
    private void cacheSatelliteIdBParamListMap() {
        List<BParam> allParams = paramService.list();
        Map<Long, List<BParam>> satelliteIdBParamsMap = allParams.stream().collect(Collectors.groupingBy(BParam::getSatelliteId));
        satelliteIdBParamsMap.forEach((satelliteId, bParams) -> {
            Map<String, String> pkgCodeBParamJsonsMap = new HashMap<>();
            bParams.stream().collect(Collectors.groupingBy(e -> e.getParaCode().substring(0, 2)))
                    .forEach((key, value) -> pkgCodeBParamJsonsMap.put(key, JacksonUtil.toJsonString(value)));
            redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPARAM_SATELLITEID_PKGCODE_BPARAMS, satelliteId), pkgCodeBParamJsonsMap);
        });
    }

    /**
     * 缓存key-paraCode value-bParam的Map
     */
    private void cacheParaCodeBParamMap() {
        Map<Long, List<BParam>> satelliteIdBParamsMap = paramService.list().stream().collect(Collectors.groupingBy(BParam::getSatelliteId));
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
     * key-specCode value-BSpec
     */
    private void cacheSpecCodeBSpecMap() {
        Map<Long, List<BSpec>> collect = specService.list().stream().collect(Collectors.groupingBy(BSpec::getSatelliteId));
        collect.forEach((satelliteId, bSpecList) -> {
            Map<String, String> specCodeBSpecMap = new HashMap<>();
            bSpecList.forEach(e -> specCodeBSpecMap.put(e.getCode(), JacksonUtil.toJsonString(e)));
            redisService.hSetAll(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BSPEC_SATELLITEID_CODE_BSPEC, satelliteId), specCodeBSpecMap);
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
}
