package com.ht.cloud.constant;

/**
 * @program: sat-manager-cloud
 * @description: Redis Keys
 * @author: JiachengLai
 * @create: 2021-03-29
 **/

public class RedisGlobalConstant {

    /* =====================数据库内容缓存Redis Keys======================================== */
    /**
     * 缓存b_telemetry_format表中的所有数据,field-satelliteId value-bTelemetryFormat对象Json
     */
    public static final String HASH_SMC_BTELEMETRYFORMAT = "SMC:BTelemetryFormat";

    /**
     * key-satelliteId field-pkgFlag value-bPkgJson
     */
    public static final String HASH_SMC_BPACKAGE_SATELLITEID_PKGFLAG_BPKG = "SMC:BPACKAGE:SATELLITEID:%s";

    /**
     * key-satelliteId field-pkgCode(paramCode.substring(0,2)) value-bParamsJson
     */
    public static final String HASH_SMC_BPARAM_SATELLITEID_PKGCODE_BPARAMS = "SMC:BPARAM:SATELLITEID:%s";

    /**
     * key-satelliteId field-paraCode value-bParamJson
     */
    public static final String HASH_SMC_BPARAM_SATELLITEID_PARACODE_BPARAM = "SMC:BPARAM:SATELLITEID:%s";

    /**
     * key-satelliteId field-code value-bCurveJson
     */
    public static final String HASH_SMC_BCURVE_SATELLITEID_CODE_BCURVE = "SMC:BCURVE:SATELLITEID:%s";

    /**
     * key-satelliteId field-curveId value-bCurvePointsJson
     */
    public static final String HASH_SMC_BCURVEPOINT_SATELLITEID_CURVEID_BCURVEPOINTS = "SMC:BCURVEPOINT:SATELLITEID:%s";

    /**
     * key-satelliteId field-code value-bSpecJson
     */
    public static final String HASH_SMC_BSPEC_SATELLITEID_CODE_BSPEC = "SMC:BSPEC:SATELLITEID:%s";

    /**
     * 缓存b_satellite表中的所有数据,field-satelliteId value-bSatellite对象Json
     */
    public static final String HASH_SMC_BSATELLITE = "SMC:BSATELLITE";

    /* =====================模块专属Redis Keys======================================== */
    /**
     * sat-telemetry微服务所用内容
     * key-satelliteId field-自定义 value-自定义
     * field-satelliteTime 星时
     * field-delayedSatelliteTime 延时遥测星时
     * field-telemetryFrame 历史遥测帧数据
     */
    public static final String HASH_SMC_SATTELEMETRY_SATELLITEID = "SMC:SATTELEMETRY:SATELLITEID:%s";

}
