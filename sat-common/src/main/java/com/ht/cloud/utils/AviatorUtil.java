package com.ht.cloud.utils;

import com.googlecode.aviator.AviatorEvaluator;
import lombok.extern.slf4j.Slf4j;

import java.util.HashSet;
import java.util.Set;

/**
 * @program: sat-manager-cloud
 * @description: aviator工具类
 * @author: JiachengLai
 * @create: 2022-06-23
 **/

@Slf4j
public class AviatorUtil {

    /**
     * AviatorUtil是否已被初始化
     */
    public static Boolean initialized = false;

    /**
     * 初始化AviatorUtil
     */
    public static void init(Class FormulaParserClazz) {
        try {
            AviatorEvaluator.importFunctions(FormulaParserClazz);
            initialized = true;
        } catch (Exception e) {
            log.error("AviatorUtil初始化失败！", e);
        }
    }

    /**
     * 执行表达式，返回Double值
     */
    public static Double executeDouble(String exp) {
        validateInit();
        return (Double) AviatorEvaluator.execute(exp);
    }

    /**
     * 执行某星表达式，返回Double值
     */
    public static Double executeDouble(Long satelliteId, String exp) {
        validateInit();
        return executeDouble(insertSatelliteId(satelliteId, exp));
    }

    /**
     * 执行表达式，返回Boolean值
     */
    public static Boolean executeBoolean(String exp) {
        validateInit();
        return (Boolean) AviatorEvaluator.execute(exp);
    }

    /**
     * 执行某星表达式，返回Boolean值
     */
    public static Boolean executeBoolean(Long satelliteId, String exp) {
        validateInit();
        return executeBoolean(insertSatelliteId(satelliteId, exp));
    }

    /**
     * 插入卫星id到自定义函数中的第一个参数
     */
    public static String insertSatelliteId(Long satelliteId, String exp) {
        /* 抽取表达式中自定义函数头 */
        Set<String> funSet = new HashSet<>(RegexUtil.getAll("\\$\\.(.*?)\\(", exp));
        /* 在每个自定义函数参数中添加卫星id */
        for (String fun : funSet) {
            String replaceReg = String.format("%s%s%s", "\\$\\.", fun.substring(2, fun.length() - 1), "\\(");
            String replacement = String.format("%s%s%s,", "\\$", fun.substring(1), satelliteId);
            exp = exp.replaceAll(replaceReg, replacement);
        }
        return exp;
    }

    /**
     * 预检初始化情况
     */
    public static void validateInit() {
        if (!initialized) {
            throw new RuntimeException("AviatorUtil未使用init()进行初始化操作！");
        }
    }
}
