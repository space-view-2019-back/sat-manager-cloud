package com.ht.cloud.bo.param;

import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.ParamProcessCache;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.*;
import com.ht.cloud.service.impl.CacheService;
import com.ht.cloud.utils.*;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import javax.script.ScriptException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud-custom-package
 * @description: 根据解析协议解析的遥测参数
 * @author: JiachengLai
 * @create: 2022-07-13
 **/
@Slf4j
@Getter
@Setter
public class ProtocolParam {
    /**
     * 参数源码值（十六进制）
     */
    private String rawValue;

    /**
     * 遥测参数
     */
    private BParam param;

    /**
     * 自定义参数
     */
    private BCustomizedParam customizedParam;

    /**
     * 关联卫星
     */
    private BSatellite satellite;

    /**
     * 堵死构造，要构造使用make函数
     */
    private ProtocolParam() {
    }

    /**
     * 堵死构造，要构造使用make函数
     */
    private ProtocolParam(BSatellite satellite, BParam param) {
        this.satellite = satellite;
        this.param = param;
    }

    /**
     * 构建根据解析协议解析的遥测参数对象
     *
     * @param satellite       对应卫星
     * @param customizedParam 用户自定义解析参数
     */
    public static ProtocolParam make(BSatellite satellite, BCustomizedParam customizedParam) {
        return make(satellite, BParam.convertBCustomizedParam(customizedParam));
    }

    /**
     * 构建根据解析协议解析的遥测参数对象
     *
     * @param satellite 对应卫星
     * @param param     遥测参数
     */
    public static ProtocolParam make(BSatellite satellite, BParam param) {
        return new ProtocolParam(satellite, param);
    }

    /**
     * 获取参数源码值（未与掩码值相与）
     *
     * @param param 遥测参数配置
     * @param data  遥测包数据（hex）
     * @return 未与掩码值相与的源码值（十六进制）
     */
    public static String extractUnmaskedRawValueHex(BParam param, String data) {
        /* 传入的data是遥测包数据 */
        int start = param.getParaOffset() << 1;
        // 截取源码值
        return data.substring(start, start + (param.getParaLen() << 1));
    }

    /**
     * 获取参数二进制源码值
     *
     * @param param 遥测参数配置
     * @param data  遥测包数据（hex）
     * @return 源码值（十六进制）
     */
    public static String extractMaskedRawValueHex(BParam param, String data) throws Exception {
        /* 将源码值与掩码相与 */
        String rawValueBin = HexUtil.hex2Bin(extractUnmaskedRawValueHex(param, data));
        return extractMaskedRawValueBin(rawValueBin, param.getBitStart(), param.getBitEnd(), param.getRawValueHexLen());
    }

    /**
     * 获取参数二进制源码值
     *
     * @param data           原始数据（bin）
     * @param bitStart       数据位起始位置
     * @param bitEnd         数据位结束位置
     * @param rawValueHexLen 源码值16进制长度
     * @return 源码值（十六进制）
     */
    public static String extractMaskedRawValueBin(String data, Integer bitStart, Integer bitEnd, Integer rawValueHexLen) throws Exception {
        return HexUtil.bin2Hex(data.substring(bitStart, bitEnd), rawValueHexLen);
    }

    /**
     * 参数解析
     */
    public BParamData unpack(Long taskId, DelayFlagEnum delayFlag, String unmaskedRawValueHex,
                             LocalDateTime satelliteTime, LocalDateTime insertTime,
                             SaveDataSource saveDataSource) throws Exception {
        /* 存在未知解析协议直接忽略，不用解析 */
        Long paramId = this.param.getId();

        try {
            /* 先拿历史缓存 */
            ParamProcessCache paramProcessCache = CacheService.getParamProcessCache(paramId, unmaskedRawValueHex);
            if (paramProcessCache != null) {
                /* 如果存在解析缓存，直接读取解析缓存 */
                return new BParamData(this.param, delayFlag.isDelayed(),
                        paramProcessCache.getRawValue(), paramProcessCache.getParamValue(), paramProcessCache.getParamValueDetail(),
                        satelliteTime, insertTime, taskId, saveDataSource);
            }

            /* 不存在解析缓存，开始解析 */
            Double rawValueDetail, paramValue;
            String paramValueDetail;
//            log.info("参数{}未命中，源码值类型{}，解析方式为{}",
//                    this.param.getParaCode() + "_" + this.param.getParaName(),
//                    this.param.getRawValueType(), this.param.getProcId());
            // 将源码值与掩码值相与
            String rawValueHex = ProtocolParam.extractMaskedRawValueBin(
                    HexUtil.hex2Bin(unmaskedRawValueHex),
                    this.param.getBitStart(), this.param.getBitEnd(), this.param.getRawValueHexLen());
            // 转换源码值
            ProcIdTypeEnum procIdType = this.param.getProcId();
            rawValueDetail = getRawValueDetail(rawValueHex, this.param.getRawValueType(), procIdType);
            // 源码值解析值根据协议转换为工程值
            paramValue = getParamValue(this.param, rawValueDetail, procIdType, delayFlag);
            // 工程值格式化
            paramValueDetail = getParamValueDetail(this.param, paramValue);
            // 将解析结果置入缓存
            CacheService.putParamProcessCache(paramId, unmaskedRawValueHex, rawValueHex, paramValue, paramValueDetail);

            /* 构建BParamData对象 */
            return new BParamData(
                    this.param, delayFlag == DelayFlagEnum.DELAYED,
                    rawValueHex, paramValue, paramValueDetail,
                    satelliteTime, insertTime, taskId, saveDataSource);
        } catch (Exception e) {
            String cnName = this.satellite.getCnName();
            String paraCode = this.param.getParaCode();
            log.error(String.format("卫星[%s]参数[%s]解析异常！原因为[%s]", cnName, paraCode, e.getMessage()), e);
            return null;
        }
    }

    /**
     * 根据源码值类型转换源码值
     *
     * @param rawValue     源码值(十六进制)
     * @param rawValueType 源码值类型
     * @param procIdType   处理方式（源码值解析还需要根据最后的参数解析方式来决定）
     */
    public static Double getRawValueDetail(String rawValue, RawValueTypeEnum rawValueType, ProcIdTypeEnum procIdType) throws Exception {
        Double rawValueDetail = null;

        /* 如果解析类型是曲线，不管工程值类型基础库中配的是什么，都直接转10进制 */
        if (ProcIdTypeEnum.CURVE == procIdType) {
            return (double) HexUtil.toLongDec(rawValue, RadixEnum.HEX);
        }

        switch (rawValueType) {
            case DOUBLE: { // 双精度
                String rawValueBin = HexUtil.hex2Bin(rawValue);
                /* 双精度可能用于的处理方法为 双精度和补码曲线 */
                if (ProcIdTypeEnum.COMPLEMENT_CURVE == procIdType) { // 补码曲线
                    // 第一位为符号位 截取出来得到最终值
                    double signMultiplier = 1.0;
                    char sign = rawValueBin.charAt(0);// 符号位
                    if (sign == '1') {
                        // 替代三元运算符，略微提高性能
                        signMultiplier = -1.0;
                    }
                    rawValueDetail = HexUtil.toIntDec(rawValueBin.substring(1), RadixEnum.BIN) * signMultiplier;
                } else { // 双精度
                    // 转为double
                    rawValueDetail = HexUtil.bin2Double(rawValueBin);
                }
                break;
            }
            case FLOAT: {// 浮点数
                /* 浮点数可能用于的处理方法为 浮点、曲线、温度 */
                if (ProcIdTypeEnum.TEMPERATURE == procIdType || ProcIdTypeEnum.COMPLEMENT_CURVE == procIdType) { // 温度/补码曲线
                    // 转为无符号整形
                    rawValueDetail = (double) HexUtil.toLongDec(rawValue, RadixEnum.HEX);
                } else {
                    // 转为float
                    String rawValueBin = HexUtil.hex2Bin(rawValue);
                    rawValueDetail = Double.valueOf(HexUtil.bin2Float(rawValueBin));
                }
                break;
            }
            case UNSIGNED_INTEGER: {// 无符号整数
                // 转为Long达到无符号整数目的
                rawValueDetail = (double) HexUtil.toLongDec(rawValue, RadixEnum.HEX);
                break;
            }
            case SIGNED_INTEGER: {// 有符号整数_最高位: 符号位
                // 第一位为符号位 截取出来得到最终值
                String rawValueBin = HexUtil.hex2Bin(rawValue);
                char sign = rawValueBin.charAt(0);// 符号位
                String numBinStr = rawValueBin.substring(1);// 数值位
                rawValueDetail = (double) (HexUtil.toIntDec(numBinStr, RadixEnum.BIN) * (sign == '0' ? 1 : -1));// 转Integer
                break;
            }
            default:
        }

        return rawValueDetail;
    }

    /**
     * 源码值解析值根据协议转换为工程值
     *
     * @param param          遥测参数
     * @param rawValueDetail 源码值详情
     * @param procIdType     工程值转换协议
     */
    public static Double getParamValue(BParam param,
                                       Double rawValueDetail,
                                       ProcIdTypeEnum procIdType,
                                       DelayFlagEnum delayFlag) throws Exception {
        Double paramValue;

        switch (procIdType) {
            case COMPLEMENT:           // 补码
                paramValue = handleComplement(param, rawValueDetail);
                break;
            case DOUBLE:               // 双精度
            case DIRECT_READ:          // 直读
            case FLOAT:                // 浮点数
            case DESCRIPTION:          // 描述
                paramValue = rawValueDetail;
                break;
            case CURVE:                // 曲线
                paramValue = handleCurveType(param, rawValueDetail);
                break;
            case COMPLEMENT_CURVE:     // 补码曲线
                paramValue = handleCurveType(param, handleComplement(param, rawValueDetail));
                break;
            case TEMPERATURE:          // 温度
                paramValue = handleTemperature(param, rawValueDetail, delayFlag);
                break;
            case OTHER_HANDLER:        // 外挂处理
                paramValue = handleOtherHandler(param, rawValueDetail);
                break;
            default:
                throw new RuntimeException(String.format("不存在的解析协议[%s]!", procIdType.getType()));
        }
        return paramValue;
    }

    /**
     * 获取工程值详情（转描述或保留到小数点后四位）
     */
    public String getParamValueDetail(BParam param, Double paramValue) {
        ProcIdTypeEnum procId = param.getProcId();
        /* 根据描述值类型来进行处理 */
        if (procId == ProcIdTypeEnum.DESCRIPTION ||
                (procId == ProcIdTypeEnum.OTHER_HANDLER && StrUtil.isNotBlank(param.getProcDesc()))) {
            return this.handleDescription(param, paramValue.longValue());
        }

        /* 若值中有科学计数e */
        BigDecimal bigDecimal = new BigDecimal(paramValue);
        String paramValueStr = bigDecimal.setScale(4, RoundingMode.HALF_DOWN).toString(); // 保留到4位小数点

        /* 若值无小数，则去掉.0  */
        if (paramValueStr.endsWith(".0000")) {
            paramValueStr = paramValueStr.substring(0, paramValueStr.length() - 5);
        }

        /* 非描述类型直接加个单位 */
        String paraUnit = param.getParaUnit();
        if (ObjectUtil.isNull(paraUnit)) {
            return paramValueStr;
        }
        return paramValueStr + paraUnit;
    }

    /**
     * 处理补码，将源码值转化为对应的补码
     * 正数直接返回
     * 负数取反+1
     */
    public static Double handleComplement(BParam param, Double rawValueDetail) throws Exception {
        if (rawValueDetail >= 0) {
            return rawValueDetail;
        }

        long rawValueLong = rawValueDetail.longValue();
        /* 去除符号位 */
        rawValueLong = -rawValueLong;
        /* 取反，再加1 */
        long mask = (1L << ((param.getRawValueHexLen() << 2) - 1)) - 1;
        long complement = ((~rawValueLong) & mask) + 1;  // Directly compute the two's complement using bit operations
        /* 加上符号位 */
        return (double) -complement;
    }

    /**
     * 处理曲线
     */
    public static Double handleCurveType(BParam param, Double rawValueType) throws Exception {
        String procDesc = param.getProcDesc();
        long satelliteId = param.getSatelliteId();
        /* 根据Code查找曲线表中对应项 */
        Object bCurveJson = ServiceUtil.util.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BCURVE_SATELLITEID_CODE_BCURVE, satelliteId), procDesc);
        if (ObjectUtil.isNull(bCurveJson)) {
            throw new RuntimeException(String.format("对应曲线解析方式%s在曲线表中不存在！", procDesc));
        }
        BCurve bCurve = JacksonUtil.parseObject(bCurveJson.toString(), BCurve.class);

        /* 计算曲线 */
        Object bCurvePoints = ServiceUtil.util.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BCURVEPOINT_SATELLITEID_CURVEID_BCURVEPOINTS, satelliteId), bCurve.getId());
        if (ObjectUtil.isNull(bCurvePoints)) {
            throw new RuntimeException(String.format("对应曲线%s对应曲线点不存在！", procDesc));
        }
        List<BCurvePoint> bCurvePointList = JacksonUtil.parseObject(bCurvePoints.toString(), new TypeReference<List<BCurvePoint>>() {
        });
        int curvePointSize = bCurvePointList.size();
        if (curvePointSize > 2) {// 不属于y=ax+b类型 通过在曲线点表中匹配点求平均值计算
            List<Double> bCurvePointXList = bCurvePointList.stream().map(BCurvePoint::getPointX).collect(Collectors.toList());
            int bCurvePointXIndex;
            /* 二分查找离给定值最近的点 */
            bCurvePointXIndex = CommonUtil.binarySearch(bCurvePointXList, rawValueType);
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
            double xDValue = rawValueType - firstPoint.getPointX();
            return firstPoint.getPointY() + xDValue * valueEachPear;
        } else if (curvePointSize == 2) {// 属于y=ax+b类型
            BCurvePoint bCurvePoint0 = bCurvePointList.get(0);
            BCurvePoint bCurvePoint1 = bCurvePointList.get(1);
            double[] constantsFromLinearEquation = CalculateUtil.getConstantsFromLinearEquation(bCurvePoint0.getPointX(), bCurvePoint0.getPointY(), bCurvePoint1.getPointX(), bCurvePoint1.getPointY());
            return constantsFromLinearEquation[0] * rawValueType + constantsFromLinearEquation[1];
        } else {
            throw new RuntimeException(String.format("对应曲线解析方式%s在曲线点表中数量不足2点！", procDesc));
        }
    }

    /**
     * 处理温度
     */
    public static Double handleTemperature(BParam param, Double unhandledParamValue, DelayFlagEnum delayFlag) throws Exception {
        Long satelliteId = param.getSatelliteId();
        String paraCode = param.getParaCode();

        /* 获取温度解析配置 */
        Object bSpecJson = ServiceUtil.util.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BSPEC_SATELLITEID_CODE_TEMPERATURE, satelliteId), paraCode);
        if (ObjectUtil.isNull(bSpecJson)) {
            throw new RuntimeException("找不到对应温度解析规则！");
        }
        BTemperature temperature = JacksonUtil.parseObject(bSpecJson.toString(), BTemperature.class);

        /* 获取热敏电阻配置 */
        Long thermistorId = temperature.getThermistorId();
        Object bThermistorJson = ServiceUtil.util.redisService.hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_BTHERMISTOR_ID_BTHERMISTOR, String.valueOf(thermistorId));
        if (ObjectUtil.isNull(bThermistorJson)) {
            throw new RuntimeException("温度解析异常,找不到对应热敏电阻类型！");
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
            throw new RuntimeException(String.format("温度解析异常,热敏电阻电压计算异常，算式为[%s]！", voltageFormula));
        }

        /* 判断基准电压类型 */
        String referenceVoltage = temperature.getReferenceVoltage();
        double referenceVoltageValue;
        Matcher matcher = RegexUtil.getMatcher("[A-Za-z]+", referenceVoltage);
        if (matcher.find()) {
            /* 若存在字母，则是基准电压是其他参数的值 */
            // 获取参数代号的对应参数
            BParam matchedParam = CacheService.getBParam(satelliteId, referenceVoltage);
            if (ObjectUtil.isNull(matchedParam)) {
                throw new RuntimeException(String.format("温度解析异常,基准电压参数[%s]不存在！", referenceVoltage));
            }
            // 获取参数历史值
            BParamData matchedParamData;
            if (delayFlag == DelayFlagEnum.DELAYED) {
                matchedParamData = ServiceUtil.getCustomRedisService().getDelayedBParamData(matchedParam);
            } else {
                matchedParamData = ServiceUtil.getCustomRedisService().getBParamData(matchedParam);
            }
            if (ObjectUtil.isNull(matchedParamData)) {
                throw new RuntimeException(String.format("温度解析异常,基准电压参数[%s]无历史值！", referenceVoltage));
            }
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
            throw new RuntimeException(String.format("温度解析异常,上拉电阻类型[%s]异常！", resistanceType));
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
            throw new RuntimeException(String.format("温度解析异常,热敏电阻温度计算异常,算式：[%s]！", trFormula));
        }
        return thermistorTemperature;
    }

    /**
     * 处理外挂类型
     */
    public static Double handleOtherHandler(BParam param, Double rawValueDetail) {
        if (StrUtil.isNotBlank(param.getProcDesc())) {
            // 若ProcDesc不为空则为外挂处理类型中的描述类型
            return rawValueDetail;
        } else {
            String paraValueHex = HexUtil.hex2ASCII(Long.toHexString(rawValueDetail.longValue()));
            return (double) HexUtil.toLongDec(paraValueHex, RadixEnum.HEX);
        }
    }

    /**
     * 处理描述值
     */
    private String handleDescription(BParam param, Long paramValue) {
        /* 处理描述的proc_desc */
        String[] splitProcDesc = param.getProcDesc().split("\\|"); // 根据|将每种描述分隔开
        for (String procDescTemp : splitProcDesc) {
            // 匹配原码对应的描述
            if (procDescTemp.startsWith(paramValue + "-")) {
                return procDescTemp;
            }
        }
        return paramValue.toString();
    }
}
