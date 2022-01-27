package com.ht.cloud.bo.pkg;

import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ht.cloud.bo.frame.SuSatTypeTelemetryFrame;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.ProcIdTypeEnum;
import com.ht.cloud.enums.RawValueTypeEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.utils.*;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import javax.script.ScriptException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

import static com.ht.cloud.enums.RawValueTypeEnum.getEnumByType;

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
    /* 包识别区 */
    private String version;                     // 版本号(Bin)
    private String type;                        // 类型，用于与遥控包区分(Bin)
    private String subHeaderSign;               // 副导头标识(Bin)

    /* 应用过程识别中包含字段 */
    private String packageContentType;          // 应用过程识别(包内容种类),二进制
    private String delayFlag;                   // 延时遥测标志(Bin)
    private String packageType;                 // 遥测包种类(Bin)

    /* 包顺序控制区 */
    private String groupSign;                   // 分组标志(Bin)
    private String packageCount;                // 包顺序计数(Bin)

    /* 包长 */
    private String packageLen;                  // 包长(Bin)

    /* 包数据域 */
    private String packageData;                 // 包数据域(Bin)

    /* 自定义参数 */
    private boolean isDelayed;                  // 是否是延遥,true-延时 false-实时
    private BPackage bPackage;                  // 对应的遥测包
    private String satelliteCnName;             // 卫星中文名
    @JsonIgnore
    private SuSatTypeTelemetryFrame frame;      // 所属遥测帧
    List<BParam> params = new ArrayList<>();    // 遥测数据包中的参数表

    public SuSatTypeTelemetryPackage() {
    }

    @Override
    public List<BParamData> unpack(LocalDateTime paramInsertTime) {
        /* 根据遥测数据包类型获取相应的遥测数据包内参数表 */
        long satelliteId = this.frame.getSatelliteId();
        Object pkgParams = ServiceUtil.serviceUtil.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPARAM_SATELLITEID_PKGCODE_BPARAMS, satelliteId), this.bPackage.getPkgCode());
        if (pkgParams == null) {
            log.error("{},无此类型包（{}）参数", satelliteCnName, this.bPackage.getPkgCode());
            return new ArrayList<>();
        }
        List<BParam> params = JacksonUtil.parseObject(pkgParams.toString(), new TypeReference<List<BParam>>() {
        });

        /* 如果是固定遥测包，且所解析参数为星时，则将最新星时放到Redis中备用 */
        if (this.packageType.equals(this.frame.getFixedPackageCode())) {
            /* 获取星时配置 */
            ObjectNode packageConfig = this.frame.getPackageConfig();
            JsonNode satelliteTimeCode = packageConfig.get("星时参数代号");
            JsonNode satelliteTimeMillisecondCode = packageConfig.get("星时毫秒值参数代号");
            JsonNode baseTime = packageConfig.get("星时基准时间");
            if (satelliteTimeCode.isNull()) {
                throw new RuntimeException("packageConfig中未配置星时参数代号");
            }
            if (satelliteTimeMillisecondCode.isNull()) {
                throw new RuntimeException("packageConfig中未配置星时毫秒值参数代号");
            }
            if (baseTime.isNull()) {
                throw new RuntimeException("packageConfig中未配置星时基准时间");
            }
            /* 获取星时参数解析规则 */
            String secondParamJson = ServiceUtil.serviceUtil.redisService.hGet(
                    String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPARAM_SATELLITEID_PARACODE_BPARAM, satelliteId)
                    , satelliteTimeCode.asText()).toString();
            String second = this.getRawValue(JacksonUtil.parseObject(secondParamJson, BParam.class));
            String millisecondParamJson = ServiceUtil.serviceUtil.redisService.hGet(
                    String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPARAM_SATELLITEID_PARACODE_BPARAM, satelliteId)
                    , satelliteTimeMillisecondCode.asText()).toString();
            String millisecond = this.getRawValue(JacksonUtil.parseObject(millisecondParamJson, BParam.class));
            /* 获取当前星时 */
            LocalDateTime baseLocalDateTime = DateUtil.toLocalDateTime(baseTime.asText(), "yyyy-MM-dd HH:mm:ss");
            LocalDateTime satelliteTime = baseLocalDateTime
                    .plusSeconds(Long.parseLong(second, 16))
                    .plusNanos(Long.parseLong(millisecond, 16) * 1000000);
            /* 将星时放入缓存 */
            ServiceUtil.serviceUtil.redisService.hSet(
                    String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId)
                    , this.isDelayed ? "delayedSatelliteTime" : "satelliteTime"
                    , DateUtil.format(satelliteTime, "yyyy-MM-dd HH:mm:ss.SSS"), 600);
        }

        /* 获取当时星时 */
        Object satelliteTimeJson = ServiceUtil.serviceUtil.redisService.hGet(String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_CACHE_SATELLITEID, satelliteId), this.isDelayed ? "delayedSatelliteTime" : "satelliteTime");
        if (satelliteTimeJson == null) { // 若项目刚启动可能存在暂无延时遥测星时问题
            log.info("{},当前暂无delayedSatelliteTime，当前遥测帧延时遥测包已被丢弃！", satelliteCnName);
            return new ArrayList<>();
        }
        LocalDateTime satelliteTime = DateUtil.toLocalDateTime(satelliteTimeJson.toString(), "yyyy-MM-dd HH:mm:ss.SSS");

        /* 遥测包各参数解析 */
        int bParamListLength = params.size();
        List<BParamData> paramDataList = Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch latch = new CountDownLatch(bParamListLength);
        for (int i = 0; i < bParamListLength; i++) {
            int finalI = i;
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                BParam bParam = params.get(finalI);
                try {
                    /* 获取工程值，源码值，源码值详情 */
                    if (bParam.getParaLen() == 0 || StrUtil.isEmpty(bParam.getParaMask())) {
                        return;
                    }
                    String rawValue = this.getRawValue(bParam);
                    Double unhandledParamValue = this.getUnhandledParamValue(bParam, rawValue);
                    Double paramValue = this.getParamValue(bParam, unhandledParamValue);
                    if (paramValue == null) {
                        String paraCode = bParam.getParaCode();
                        log.error("{},参数{}解析不出工程值！", satelliteCnName, paraCode);
                        return;
                    }
                    String paramValueDesc = this.getParamValueDesc(bParam, paramValue);

                    /* 构建BParamData */
                    BParamData paramData = new BParamData();
                    paramData.setRawValue(rawValue);
                    paramData.setParamValue(paramValue);
                    paramData.setParamValueDetail(paramValueDesc);
                    paramData.setDelayFlag(this.isDelayed);
                    paramData.setSatelliteTime(satelliteTime);
                    paramData.setInsertTime(paramInsertTime);
                    paramData.setParamId(bParam.getId());
                    paramData.setSatelliteId(bParam.getSatelliteId());
                    paramData.setTelemetryPlanId(this.frame.getTelemetryPlanId());
                    paramData.setFrameDataInsertTime(this.frame.getFrameInsertTime());
                    paramData.setNeedHealthCheck(this.frame.getNeedHealthCheck());
                    paramData.setNeedCorrectTime(this.frame.getNeedCorrectTime());
                    paramData.setNeedPushByWebSocket(this.frame.getNeedPushByWebSocket());
                    paramData.setDeleteFlag(false);

                    /* MQ发送给健康判断微服务 */
                    paramDataList.add(paramData);
                } catch (Exception e) {
                    log.error(String.format("%s中参数%s解析异常", satelliteCnName, bParam.getParaCode()), e);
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
     * 根据参数在参数表中的偏移量、长度、掩码值获得参数源码的二进制值
     */
    @Override
    public String getRawValue(BParam bParam) {
        /* 获得参数表中当前参数偏移量 和 长度 及 掩码*/
        Integer paramOffset = bParam.getParaOffset();
        Integer paraLen = bParam.getParaLen();
        String paraMask = bParam.getParaMask().trim().substring(2);// 去掉0x
        int paraMaskLength = paraMask.length();

        /* 根据值和掩码得出值 */
        String valueBin = StrUtil.subWithLength(this.packageData, paramOffset << 3, paraLen << 3);

        if (StrUtil.isEmpty(valueBin)) {
            throw new RuntimeException(this.satelliteCnName + "中参数" + bParam.getParaCode() + "截取源码错误，请检查参数解析规则！");
        }

        Long valueLong = Long.parseLong(valueBin, 2);
        Long paraMaskLong = Long.parseLong(paraMask, 16);
        long tempResultLong = valueLong & paraMaskLong;

        /* 根据掩码值中末尾0的个数获得源码二进制值所占位 */
        String paraMaskBinStr = HexUtil.toFixedLengthBinString(paraMaskLong, paraMaskLength << 2);// 掩码值的二进制字符串
        int valueOffset = 0;
        for (int j = paraMaskBinStr.length() - 1; j >= 0; j--) {
            if (paraMaskBinStr.charAt(j) == '0') {
                valueOffset++;
            } else {
                break;
            }
        }
        Long resultLong = tempResultLong >> valueOffset;

        return HexUtil.toFixedLengthHexString(resultLong, paraMaskLength);
    }

    @Override
    Double getUnhandledParamValue(BParam param, String rawValue) {
        Double unhandledParamValue = null;
        RawValueTypeEnum rawValueType = getEnumByType(param.getRawValueType());
        ProcIdTypeEnum procId = ProcIdTypeEnum.getEnumByType(param.getProcId());
        String rawValueBin = HexUtil.hex2Bin(rawValue);
        switch (rawValueType) {
            case DOUBLE:// 双精度
                /* 双精度可能用于的处理方法为 双精度和补码曲线 */
                if (ProcIdTypeEnum.COMPLEMENT_CURVE == procId) { // 补码曲线
                    // 第一位为符号位 截取出来得到最终值
                    char sign = rawValueBin.charAt(0);// 符号位
                    String numStr = rawValueBin.substring(1);// 数值
                    unhandledParamValue = (double) (Integer.parseInt(numStr, 2) * (sign == '0' ? 1 : -1));
                } else { // 双精度
                    // 转为double
                    unhandledParamValue = HexUtil.radixStr2Double(rawValueBin, 2);
                }
                break;
            case FLOAT:// 浮点数
                /* 浮点数可能用于的处理方法为 浮点、曲线、温度 */
                if (ProcIdTypeEnum.TEMPERATURE == procId || ProcIdTypeEnum.COMPLEMENT_CURVE == procId) { // 温度/曲线
                    // 转为无符号整形
                    unhandledParamValue = (double) Long.parseLong(rawValueBin, 2);
                } else {
                    // 转为float
                    unhandledParamValue = Double.valueOf(HexUtil.radixStr2Float(rawValueBin, 2));
                }
                break;
            case UNSIGNED_INTEGER:// 无符号整数
                // 转为Long达到无符号整数目的
                unhandledParamValue = (double) Long.parseLong(rawValueBin, 2);
                break;
            case SIGNED_INTEGER:// 有符号整数_最高位: 符号位
                // 第一位为符号位 截取出来得到最终值
                char sign = rawValueBin.charAt(0);// 符号位
                String numBinStr = rawValueBin.substring(1);// 数值位
                unhandledParamValue = (double) (Integer.parseInt(numBinStr, 2) * (sign == '0' ? 1 : -1));// 转Integer
                break;
            default:
        }

        /* 如果解析类型是曲线，不管工程值类型基础库中配的是什么，都直接转10进制 */
        if (ProcIdTypeEnum.CURVE == procId) {
            unhandledParamValue = (double) Long.parseLong(rawValueBin, 2);
        }
        return unhandledParamValue;
    }

    @Override
    Double getParamValue(BParam param, Double unhandledParamValue) {
        ProcIdTypeEnum procId = ProcIdTypeEnum.getEnumByType(param.getProcId());
        Double paramValue = null;
        // 根据proc_id（处理方法）解析对应位置参数
        switch (procId) {
            case COMPLEMENT:           // 补码
                paramValue = this.handleComplement(param, unhandledParamValue);
                break;
            case DOUBLE:               // 双精度
            case DIRECT_READ:          // 直读
            case FLOAT:                // 浮点数
            case DESCRIPTION:          // 描述
                paramValue = unhandledParamValue;
                break;
            case CURVE:                // 曲线
                paramValue = this.handleCurveType(param, unhandledParamValue);
                break;
            case COMPLEMENT_CURVE:     // 补码曲线
                Double complement = this.handleComplement(param, unhandledParamValue);
                paramValue = this.handleCurveType(param, complement);
                break;
            case TEMPERATURE:          // 温度
                paramValue = this.handleTemperature(param, unhandledParamValue);
                break;
            case OTHER_HANDLER:        // 外挂处理
                paramValue = this.handleOtherHandler(param, unhandledParamValue);
                break;
            default:
                break;
        }
        return paramValue;
    }

    @Override
    String getParamValueDesc(BParam param, Double paramValue) {
        ProcIdTypeEnum procId = ProcIdTypeEnum.getEnumByType(param.getProcId());
        /* 根据描述值类型来进行处理 */
        if (procId == ProcIdTypeEnum.DESCRIPTION
                || (procId == ProcIdTypeEnum.OTHER_HANDLER && StrUtil.isNotBlank(param.getProcDesc()))) {
            return this.handleDescriptionType(param, paramValue.longValue());
        } else {
            /* 若值中有科学计数e */
            BigDecimal bigDecimal = new BigDecimal(paramValue);
            String paramValueStr = bigDecimal.setScale(4, RoundingMode.HALF_DOWN).toString(); // 保留到4位小数点

            /* 若值无小数，则去掉.0  */
            if (paramValueStr.endsWith(".0000")) {
                paramValueStr = paramValueStr.substring(0, paramValueStr.length() - 5);
            }
            /* 非描述类型直接加个单位 */
            return StrUtil.concat(true, paramValueStr, param.getParaUnit());
        }
    }

    /**
     * 处理补码
     */
    private Double handleComplement(BParam param, Double unhandledParamValue) {
        long rawValueInt = unhandledParamValue.longValue();
        boolean isNegative = rawValueInt < 0;

        if (isNegative) {
            rawValueInt = Math.abs(rawValueInt);
            int rawValueBinStrLen = param.getParaMask().trim().substring(2).length() << 2;
            int rawValueBinStrDataLength = rawValueBinStrLen - 1;
            String rawValueBinStr = HexUtil.toFixedLengthBinString(rawValueInt, rawValueBinStrDataLength);
            String complement = HexUtil.getComplementBinStr(true, rawValueBinStr, rawValueBinStrDataLength).substring(1);// 去掉符号位
            return (double) (Long.parseLong(complement, 2) * -1);
        } else {// 若源码值为正，补码为其本身
            return (double) rawValueInt;
        }
    }

    /**
     * 处理曲线
     */
    public Double handleCurveType(BParam bParam, Double unhandledParamValue) {
        String procDesc = StrUtil.deleteWhitespace(bParam.getProcDesc());
        String paraCode = bParam.getParaCode();
        long satelliteId = this.frame.getSatelliteId();
        /* 根据Code查找曲线表中对应项 */
        Object bCurveJson = ServiceUtil.serviceUtil.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BCURVE_SATELLITEID_CODE_BCURVE, satelliteId), procDesc);
        if (bCurveJson == null) {
            log.error("{},参数{}对应曲线解析方式{}在曲线表中不存在！", satelliteCnName, paraCode, procDesc);
            return null;
        }
        BCurve bCurve = JacksonUtil.parseObject(bCurveJson.toString(), BCurve.class);

        /*  计算曲线 */
        Object bCurvePoints = ServiceUtil.serviceUtil.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BCURVEPOINT_SATELLITEID_CURVEID_BCURVEPOINTS, satelliteId), bCurve.getId());
        if (bCurvePoints == null) {
            log.error("{},参数{}对应曲线{}对应曲线点不存在！", satelliteCnName, paraCode, procDesc);
            return null;
        }
        List<BCurvePoint> bCurvePointList = JacksonUtil.parseObject(bCurvePoints.toString(), new TypeReference<List<BCurvePoint>>() {
        });
        int curvePointSize = bCurvePointList.size();
        if (curvePointSize > 2) {// 不属于y=ax+b类型 通过在曲线点表中匹配点求平均值计算
            List<Double> bCurvePointXList = bCurvePointList.stream().map(BCurvePoint::getPointX).collect(Collectors.toList());
            int bCurvePointXIndex = 0;
            /* 二分查找离给定值最近的点 */
            bCurvePointXIndex = CommonUtil.binarySearch(bCurvePointXList, unhandledParamValue);
            BCurvePoint firstPoint;
            BCurvePoint secondPoint;
            if (bCurvePointXIndex == 0) {// 若匹配到的点为第一个点
                firstPoint = bCurvePointList.get(bCurvePointXIndex);
                secondPoint = bCurvePointList.get(bCurvePointXIndex + 1);
            } else {// 若匹配到的不是第一个点
                // 取相近点
                BCurvePoint point = bCurvePointList.get(bCurvePointXIndex);
                BCurvePoint point1 = bCurvePointList.get(bCurvePointXIndex - 1);
                BCurvePoint point2 = bCurvePointList.get(bCurvePointXIndex + 1);
                if (point.getPointX() - point1.getPointX() < point2.getPointX() - point.getPointX()) {
                    firstPoint = point1;
                    secondPoint = point;
                } else {
                    firstPoint = point;
                    secondPoint = point2;
                }
            }
            double valueEachPear = (secondPoint.getPointY() - firstPoint.getPointY()) / (secondPoint.getPointX() - firstPoint.getPointX());
            double xDValue = unhandledParamValue - firstPoint.getPointX();
            return firstPoint.getPointY() + xDValue * valueEachPear;
        } else if (curvePointSize == 2) {// 属于y=ax+b类型
            BCurvePoint bCurvePoint0 = bCurvePointList.get(0);
            BCurvePoint bCurvePoint1 = bCurvePointList.get(1);
            double[] constantsFromLinearEquation = CalculateUtil.getConstantsFromLinearEquation(bCurvePoint0.getPointX(), bCurvePoint0.getPointY(), bCurvePoint1.getPointX(), bCurvePoint1.getPointY());
            return constantsFromLinearEquation[0] * unhandledParamValue + constantsFromLinearEquation[1];
        } else {
            log.error("{},参数{}对应曲线解析方式({})在曲线点表中数量不足2点！", satelliteCnName, paraCode, procDesc);
            return null;
        }
    }

    /**
     * 处理温度
     */
    public Double handleTemperature(BParam param, Double unhandledParamValue) {
        Long satelliteId = param.getSatelliteId();
        String paraCode = param.getParaCode();

        /* 获取温度解析配置 */
        Object bSpecJson = ServiceUtil.serviceUtil.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BSPEC_SATELLITEID_CODE_TEMPERATURE, satelliteId), paraCode);
        if (ObjectUtil.isNull(bSpecJson)) {
            log.error("{},参数{}温度解析异常，找不到对应温度解析规则！", satelliteCnName, paraCode);
            return null;
        }
        BTemperature temperature = JacksonUtil.parseObject(bSpecJson.toString(), BTemperature.class);

        /* 获取热敏电阻配置 */
        Long thermistorId = temperature.getThermistorId();
        Object bThermistorJson = ServiceUtil.serviceUtil.redisService.hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_BTHERMISTOR_ID_BTHERMISTOR, String.valueOf(thermistorId));
        if (ObjectUtil.isNull(bThermistorJson)) {
            log.error("{},参数{}温度解析异常，找不到对应热敏电阻类型！", satelliteCnName, paraCode);
            return null;
        }
        BThermistor thermistor = JacksonUtil.parseObject(bThermistorJson.toString(), BThermistor.class);

        /* 获取热敏电阻电压 */
        String thermistorValueK = temperature.getThermistorValueK();
        String thermistorValueB = temperature.getThermistorValueB();
        String voltageFormula = String.format("%s*%s+%s", thermistorValueK, unhandledParamValue, thermistorValueB);
        Double thermistorVoltage;
        try {
            thermistorVoltage = CalculateUtil.eval(voltageFormula);
        } catch (ScriptException e) {
            log.error("{},参数{}热敏电阻电压计算异常，算式为{}！", satelliteCnName, paraCode, voltageFormula);
            return null;
        }

        /* 判断基准电压类型 */
        String referenceVoltage = temperature.getReferenceVoltage();
        Double referenceVoltageValue;
        Matcher matcher = RegexUtil.getMatcher("[A-Za-z]+", referenceVoltage);
        if (matcher.find()) {
            /* 若存在字母，则是基准电压是其他参数的值 */
            // 获取参数代号的对应参数
            Object bParamJson = ServiceUtil.serviceUtil.redisService.hGet(
                    String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BPARAM_SATELLITEID_PARACODE_BPARAM, satelliteId), referenceVoltage);
            if (ObjectUtil.isNull(bParamJson)) {
                log.error("{},参数{}温度解析异常，基准电压参数{}不存在！", satelliteCnName, paraCode, referenceVoltage);
                return null;
            }
            BParam matchedParam = JacksonUtil.parseObject(bParamJson.toString(), BParam.class);
            // 获取参数历史值
            Object paramDataJson;
            if (this.isDelayed) {
                paramDataJson = ServiceUtil.serviceUtil.redisService.hGet(
                        RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID_DELAYED, String.valueOf(matchedParam.getId()));
            } else {
                paramDataJson = ServiceUtil.serviceUtil.redisService.hGet(
                        RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAMDATA_PARAMID, String.valueOf(matchedParam.getId()));
            }
            if (ObjectUtil.isNull(paramDataJson)) {
                log.error("{},参数{}温度解析异常，基准电压参数{}无历史值！", satelliteCnName, paraCode, referenceVoltage);
                return null;
            }
            BParamData matchedParamData = JacksonUtil.parseObject(paramDataJson.toString(), BParamData.class);
            referenceVoltageValue = Double.parseDouble(matchedParamData.getParamValue().toString());
        } else {
            referenceVoltageValue = Double.parseDouble(referenceVoltage);
        }

        /* 计算热敏电阻阻值 */
        Integer resistanceType = temperature.getResistanceType();
        Double fixedResistance = temperature.getFixedResistance();
        Double thermistorValue;
        if (resistanceType == 1) {
            thermistorValue = (thermistorVoltage * fixedResistance) / (referenceVoltageValue - thermistorVoltage);
        } else if (resistanceType == 2) {
            thermistorValue = ((referenceVoltageValue - thermistorVoltage) * fixedResistance) / thermistorVoltage;
        } else {
            log.error("{},参数{}上拉电阻类型{}异常！", satelliteCnName, paraCode, resistanceType);
            return null;
        }

        /* 计算热敏电阻温度 */
        String trFormula = thermistor.getTRFormula();
        Double valueA = temperature.getValueA();
        Double valueB = temperature.getValueB();
        Double valueC = temperature.getValueC();
        trFormula = trFormula.replaceAll("A", String.valueOf(valueA))
                .replaceAll("B", String.valueOf(valueB))
                .replaceAll("C", String.valueOf(valueC))
                .replaceAll("R", String.valueOf(thermistorValue));
        Double thermistorTemperature;
        try {
            thermistorTemperature = CalculateUtil.eval(trFormula);
        } catch (ScriptException e) {
            log.error("{},参数{}热敏电阻温度计算异常，算式为{}！", satelliteCnName, paraCode, trFormula);
            return null;
        }
        return thermistorTemperature;
    }

    /**
     * 处理外挂类型
     */
    private Double handleOtherHandler(BParam param, Double unhandledParamValue) {
        if (StrUtil.isNotBlank(param.getProcDesc())) {// 若ProcDesc不为空则为外挂处理类型中的描述类型
            return unhandledParamValue;
        } else {
            String paraValueHex = HexUtil.asciiHexToStr(Long.toHexString(unhandledParamValue.longValue()));
            return (double) Long.parseLong(paraValueHex, 16);
        }
    }

    /**
     * 处理描述值
     */
    private String handleDescriptionType(BParam bParam, Long paramValue) {
        String procDesc = StrUtil.deleteWhitespace(bParam.getProcDesc());
        /* 处理描述的proc_desc */
        String[] splitProcDesc = procDesc.split("\\|"); // 根据|将每种描述分隔开
        for (String procDescTemp : splitProcDesc) {
            String[] split = procDescTemp.split("-");
            // 匹配原码对应的描述
            if (split[0].equals(paramValue.toString())) {
                return paramValue + "-" + split[1];
            }
        }
        return paramValue.toString();
    }
}
