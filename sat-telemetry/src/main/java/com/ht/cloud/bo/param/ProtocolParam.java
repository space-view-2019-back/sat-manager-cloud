package com.ht.cloud.bo.param;

import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.ParamCacheData;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.*;
import com.ht.cloud.utils.*;
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.AllArgsConstructor;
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
     * 工程值类型
     */
    private ParamValueTypeEnum paraValueType;

    /**
     * 源码值类型
     */
    private RawValueTypeEnum rawValueType;

    /**
     * 参数解析协议
     */
    private ProcIdTypeEnum procId;

    /**
     * 参数解析协议描述
     */
    private String procDesc;

    /**
     * 工程值单位
     */
    private String paraUnit;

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
     * 生成BParamData对象的配置
     */
    private ParamDataConfig paramDataConfig;

    /**
     * 堵死构造，要构造使用make函数
     */
    private ProtocolParam() {
    }

    /**
     * 构建根据解析协议解析的遥测参数对象
     *
     * @param satellite       对应卫星
     * @param param           遥测参数
     * @param rawValue        参数源码值（hex）
     * @param paramDataConfig 生成BParamData对象的配置
     */
    public static ProtocolParam make(BSatellite satellite, BParam param, String rawValue, ParamDataConfig paramDataConfig) throws Exception {
        /* 构造ProtocolParam */
        ProtocolParam protocolParam = new ProtocolParam();
        protocolParam.setRawValue(rawValue);
        protocolParam.setParaValueType(param.getParaValueType());
        protocolParam.setRawValueType(param.getRawValueType());
        protocolParam.setProcId(param.getProcId());
        protocolParam.setProcDesc(param.getProcDesc());
        protocolParam.setParaUnit(param.getParaUnit());
        protocolParam.setParam(param);
        protocolParam.setSatellite(satellite);
        protocolParam.setParamDataConfig(paramDataConfig);
        return protocolParam;
    }

    /**
     * 构建根据解析协议解析的遥测参数对象
     *
     * @param satellite         对应卫星
     * @param customizedParam   用户自定义解析参数
     * @param packageData       遥测包数据
     * @param packageDataSystem 遥测包进制类型
     * @param paramDataConfig   生成BParamData对象的配置
     */
    public static ProtocolParam make(BSatellite satellite, BCustomizedParam customizedParam, String packageData, NumberSystemEnum packageDataSystem, ParamDataConfig paramDataConfig) throws Exception {
        /* 将BCustomizedParam转换为BParam */
        BParam param = BParam.convertBCustomizedParam(customizedParam);

        /* 构建ProtocolParam */
        ProtocolParam protocolParam = make(satellite, param, packageData, packageDataSystem, paramDataConfig);
        protocolParam.setCustomizedParam(customizedParam);
        return protocolParam;
    }

    /**
     * 构建根据解析协议解析的遥测参数对象
     *
     * @param satellite         对应卫星
     * @param packageData       遥测包数据
     * @param param             遥测参数
     * @param packageDataSystem 遥测包进制类型
     * @param paramDataConfig   生成BParamData对象的配置
     */
    public static ProtocolParam make(BSatellite satellite, BParam param, String packageData, NumberSystemEnum packageDataSystem, ParamDataConfig paramDataConfig) throws Exception {
        /* 提取rawValue */
        String rawValue;
        Integer paraLen = param.getParaLen();
        Integer paraOffset = param.getParaOffset();
        String paraMask = param.getParaMask();
        try {
            rawValue = extractRawValue(packageData, packageDataSystem, paraLen, paraOffset, paraMask);
        } catch (NumberFormatException e) {
            // 补全报错讯息
            throw new RuntimeException(String.format("卫星[%s]参数[%s]源码值提取位置超出遥测包长度！请检查参数规则是否正确！paraLen：[%s],paraOffset：[%s]，paraMask：[%s]",
                    satellite.getCnName(), param.getParaCode(),
                    paraLen, paraOffset, paraMask));
        } catch (Exception e) {
            // 补全报错讯息
            throw new RuntimeException(String.format("卫星[%s]参数[%s]源码值提取异常！paraLen：[%s],paraOffset：[%s]，paraMask：[%s]，原因：[%s]",
                    satellite.getCnName(), param.getParaCode(),
                    paraLen, paraOffset, paraMask,
                    e.getMessage()));
        }
        /* 构造ProtocolParam */
        ProtocolParam protocolParam = new ProtocolParam();
        protocolParam.setRawValue(rawValue);
        protocolParam.setParaValueType(param.getParaValueType());
        protocolParam.setRawValueType(param.getRawValueType());
        protocolParam.setProcId(param.getProcId());
        protocolParam.setProcDesc(param.getProcDesc());
        protocolParam.setParaUnit(param.getParaUnit());
        protocolParam.setParam(param);
        protocolParam.setSatellite(satellite);
        protocolParam.setParamDataConfig(paramDataConfig);
        return protocolParam;
    }

    public BParamData unpack() throws Exception {
        /* 存在未知解析协议直接忽略，不用解析 */
        ProcIdTypeEnum procIdType = this.getProcId();
        if (ProcIdTypeEnum.UNKNOWN.equals(procIdType)) {
            return null;
        }
        String rawValue = this.getRawValue();
        Boolean delayFlag = paramDataConfig.getDelayFlag();
        try {
            /* 先拿历史缓存 */
//            ParamCacheData cacheData = ServiceUtil.getParamCacheData(param.getId(),rawValue,delayFlag);
//            if(ObjectUtil.isNotNull(cacheData)){
//                rawValueDetail = cacheData.getRawValueDetail();
//                /* 源码值解析值根据协议转换为工程值 */
//                paramValue = cacheData.getParamValue();
//                /* 工程值格式化 */
//                paramValueDetail = cacheData.getParamValueDetail();
//            }else{
//                /* 转换源码值 */
//                rawValueDetail = getRawValueDetail(rawValue, rawValueType, this.procId);
//                /* 源码值解析值根据协议转换为工程值 */
//                paramValue = getParamValue(this.param, rawValueDetail, procIdType, delayFlag);
//                /* 工程值格式化 */
//                paramValueDetail = getParamValueDetail(this.param, paramValue);
//                ServiceUtil.putParamCacheData(param.getId(),rawValue,delayFlag,paramValue,paramValueDetail,rawValueDetail);
//            }
            /* 转换源码值 */
            Double rawValueDetail = getRawValueDetail(rawValue, rawValueType, this.procId);
            /* 源码值解析值根据协议转换为工程值 */
            Double paramValue = getParamValue(this.param, rawValueDetail, procIdType, delayFlag);
            /* 工程值格式化 */
            String paramValueDetail = getParamValueDetail(this.param, paramValue);
            /* 构建BParamData对象 */
            TelemetryParseConfig parseConfig = paramDataConfig.getParseConfig();
            BParamData paramData = new BParamData();
            paramData.setRawValue(rawValue);
            paramData.setParamValue(paramValue);
            paramData.setParamValueDetail(paramValueDetail);
            paramData.setDelayFlag(delayFlag);
            paramData.setSatelliteTime(paramDataConfig.getSatelliteTime());
            paramData.setInsertTime(parseConfig.getFrameInsertTime());
            paramData.setParamId(this.param.getId());
            paramData.setSatelliteId(this.satellite.getId());
            paramData.setTaskId(parseConfig.getTelemetryPlanId());
            paramData.setSaveDataSource(paramDataConfig.getSaveDataSource());
            return paramData;
        } catch (Exception e) {
            String cnName = this.satellite.getCnName();
            String paraCode = this.param.getParaCode();
            log.error(String.format("卫星[%s]参数[%s]解析异常！原因为[%s]", cnName, paraCode, e.getMessage()), e);
            return null;
        }
    }

    /**
     * 获取参数二进制源码值
     *
     * @param data           原始数据
     * @param dataSystemType 数据进制类型
     * @param param          遥测参数
     * @return 源码值（十六进制）
     */
    public static String extractRawValue(String data, NumberSystemEnum dataSystemType, BParam param) throws Exception {
        return extractRawValue(data, dataSystemType, param.getParaLen(), param.getParaOffset(), param.getParaMask());
    }

    /**
     * 获取参数二进制源码值
     *
     * @param data           原始数据
     * @param dataSystemType 数据进制类型
     * @param paraLen        参数字节长度
     * @param paraOffset     参数字节偏移量
     * @param paraMask       参数掩码值
     * @return 源码值（十六进制）
     */
    public static String extractRawValue(String data, NumberSystemEnum dataSystemType, Integer paraLen, Integer paraOffset, String paraMask) throws Exception {
        if (paraLen == 0 || StrUtil.isEmpty(paraMask)) {
            throw new RuntimeException(String.format(
                    "paraLen不能为0，且paraMask不能为空！[paraLen:%s，paraMask:%s]",
                    paraLen, paraMask));
        }

        /* 处理掩码 */
        paraMask = paraMask.trim().substring(2);// 去掉0x
        int paraMaskLength = paraMask.length();

        /* 根据值和掩码得出值 */
        String rawValue;
        Long rawValueLong = null;
        switch (dataSystemType) {
            case BIN:
                rawValue = StrUtil.subWithLength(data, paraOffset << 3, paraLen << 3);
                rawValueLong = Long.parseLong(rawValue, 2);
                break;
            case HEX:
                rawValue = StrUtil.subWithLength(data, paraOffset << 1, paraLen << 1);
                rawValueLong = Long.parseLong(rawValue, 16);
                break;
        }

        Long paraMaskLong = Long.parseLong(paraMask, 16);
        long tempResultLong = rawValueLong & paraMaskLong;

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
            return (double) Long.parseLong(rawValue, 16);
        }

        String rawValueBin = HexUtil.hex2Bin(rawValue);
        switch (rawValueType) {
            case DOUBLE:// 双精度
                /* 双精度可能用于的处理方法为 双精度和补码曲线 */
                if (ProcIdTypeEnum.COMPLEMENT_CURVE == procIdType) { // 补码曲线
                    // 第一位为符号位 截取出来得到最终值
                    char sign = rawValueBin.charAt(0);// 符号位
                    String numStr = rawValueBin.substring(1);// 数值
                    rawValueDetail = (double) (Integer.parseInt(numStr, 2) * (sign == '0' ? 1 : -1));
                } else { // 双精度
                    // 转为double
                    rawValueDetail = HexUtil.radixStr2Double(rawValueBin, 2);
                }
                break;
            case FLOAT:// 浮点数
                /* 浮点数可能用于的处理方法为 浮点、曲线、温度 */
                if (ProcIdTypeEnum.TEMPERATURE == procIdType || ProcIdTypeEnum.COMPLEMENT_CURVE == procIdType) { // 温度/补码曲线
                    // 转为无符号整形
                    rawValueDetail = (double) Long.parseLong(rawValueBin, 2);
                } else {
                    // 转为float
                    rawValueDetail = Double.valueOf(HexUtil.radixStr2Float(rawValueBin, 2));
                }
                break;
            case UNSIGNED_INTEGER:// 无符号整数
                // 转为Long达到无符号整数目的
                rawValueDetail = (double) Long.parseLong(rawValueBin, 2);
                break;
            case SIGNED_INTEGER:// 有符号整数_最高位: 符号位
                // 第一位为符号位 截取出来得到最终值
                char sign = rawValueBin.charAt(0);// 符号位
                String numBinStr = rawValueBin.substring(1);// 数值位
                rawValueDetail = (double) (Integer.parseInt(numBinStr, 2) * (sign == '0' ? 1 : -1));// 转Integer
                break;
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
    public static Double getParamValue(BParam param, Double rawValueDetail, ProcIdTypeEnum procIdType, Boolean delayFlag) throws Exception {
        Double paramValue = null;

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
                Double complement = handleComplement(param, rawValueDetail);
                paramValue = handleCurveType(param, complement);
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
    public static Double handleComplement(BParam param, Double rawValueDetail) throws Exception {
        long rawValueInt = rawValueDetail.longValue();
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
    public static Double handleCurveType(BParam param, Double rawValueType) throws Exception {
        String procDesc = StrUtil.deleteWhitespace(param.getProcDesc());
        long satelliteId = param.getSatelliteId();
        /* 根据Code查找曲线表中对应项 */
        Object bCurveJson = ServiceUtil.serviceUtil.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BCURVE_SATELLITEID_CODE_BCURVE, satelliteId), procDesc);
        if (ObjectUtil.isNull(bCurveJson)) {
            throw new RuntimeException(String.format("对应曲线解析方式%s在曲线表中不存在！", procDesc));
        }
        BCurve bCurve = JacksonUtil.parseObject(bCurveJson.toString(), BCurve.class);

        /*  计算曲线 */
        Object bCurvePoints = ServiceUtil.serviceUtil.redisService.hGet(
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
    public static Double handleTemperature(BParam param, Double unhandledParamValue, Boolean delayFlag) throws Exception {
        Long satelliteId = param.getSatelliteId();
        String paraCode = param.getParaCode();

        /* 获取温度解析配置 */
        Object bSpecJson = ServiceUtil.serviceUtil.redisService.hGet(
                String.format(RedisGlobalConstant.HASH_SMC_TELEMETRY_BSPEC_SATELLITEID_CODE_TEMPERATURE, satelliteId), paraCode);
        if (ObjectUtil.isNull(bSpecJson)) {
            throw new RuntimeException("找不到对应温度解析规则！");
        }
        BTemperature temperature = JacksonUtil.parseObject(bSpecJson.toString(), BTemperature.class);

        /* 获取热敏电阻配置 */
        Long thermistorId = temperature.getThermistorId();
        Object bThermistorJson = ServiceUtil.serviceUtil.redisService.hGet(RedisGlobalConstant.HASH_SMC_TELEMETRY_BTHERMISTOR_ID_BTHERMISTOR, String.valueOf(thermistorId));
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
            BParam matchedParam = ServiceUtil.getCustomRedisService().getBParam(satelliteId, referenceVoltage);
            if (ObjectUtil.isNull(matchedParam)) {
                throw new RuntimeException(String.format("温度解析异常,基准电压参数[%s]不存在！", referenceVoltage));
            }
            // 获取参数历史值
            BParamData matchedParamData;
            if (delayFlag) {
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
        if (StrUtil.isNotBlank(param.getProcDesc())) {// 若ProcDesc不为空则为外挂处理类型中的描述类型
            return rawValueDetail;
        } else {
            String paraValueHex = HexUtil.asciiHexToStr(Long.toHexString(rawValueDetail.longValue()));
            return (double) Long.parseLong(paraValueHex, 16);
        }
    }

    /**
     * 处理描述值
     */
    private String handleDescription(BParam param, Long paramValue) {
        String procDesc = StrUtil.deleteWhitespace(param.getProcDesc());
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

    /**
     * 生成BParamData对象的配置
     */
    @Getter
    @Setter
    @AllArgsConstructor
    public static class ParamDataConfig {

        /**
         * 数据延遥标识
         */
        private Boolean delayFlag;

        /**
         * 星时
         */
        private LocalDateTime satelliteTime;

        /**
         * 遥测解析配置
         */
        private TelemetryParseConfig parseConfig;

        /**
         * 入库数据源
         */
        private SaveDataSource saveDataSource;
    }
}
