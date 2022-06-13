package com.ht.cloud.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2019-12-31
 **/

public class RegexUtil {
    /**
     * 根据regex和data获取对应的Matcher
     */
    public static Matcher getMatcher(String regex, String data) {
        Pattern pattern = Pattern.compile(regex);
        return pattern.matcher(data);
    }

    /**
     * 判断是否全是中文字符
     */
    public static boolean isAllChineseCharacters(String data) {
        String regex = "^([\\u4e00-\\u9fa5])+$";
        Matcher matcher = RegexUtil.getMatcher(regex, data);
        return matcher.matches();
    }

    /**
     * 获取一段字符串中的字母和数字
     * "123ABC测试456"->["123ABC","456"]
     */
    public static String[] getNumAndLetter(String data) {
        List<String> list = new ArrayList<>();
        String regex = "[A-Za-z0-9.]+";
        Matcher matcher = RegexUtil.getMatcher(regex, data);
        while (matcher.find()) {
            list.add(matcher.group());
        }
        return list.toArray(new String[0]);
    }

    /**
     * 获取遥测参数id
     */
    public static List<String> getSnowflakeIds(String data) {
        String regex = "\\d{19}";
        Matcher matcher = getMatcher(regex, data);
        List<String> idList = new ArrayList<>();
        while (matcher.find()) {
            idList.add(matcher.group());
        }
        return idList;
    }

    public static List<Integer> getPosList(String regex, String data) {
        Matcher matcher = getMatcher(regex, data);
        List<Integer> posList = new ArrayList<>();
        while (matcher.find()) {
            posList.add(matcher.start());
        }
        return posList;
    }

    /**
     * 测试数据是否符合规则
     *
     * @param data  待测试数据
     * @param regex 正则表达式
     */
    public static Boolean test(String data, String regex) {
        return getMatcher(regex, data).matches();
    }
}
