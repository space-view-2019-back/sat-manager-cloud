package com.ht.cloud.utils;

import java.util.ArrayList;
import java.util.List;

/**
 * @program: sat_manager
 * @description:
 * @author: JiachengLai
 * @create: 2020-06-12
 **/

public class StrUtil extends cn.hutool.core.util.StrUtil {

    public static final String LEFT_BRACKET = "[";

    /**
     * 清空字符串中的空白,若str为null,会返回""
     */
    public static String deleteWhitespace(String str) {
        if (isEmpty(str)) {
            return "";
        }
        int sz = str.length();
        char[] chs = new char[sz];
        int count = 0;

        for (int i = 0; i < sz; ++i) {
            if (!Character.isWhitespace(str.charAt(i))) {
                chs[count++] = str.charAt(i);
            }
        }

        if (count == sz) {
            return str;
        } else {
            return new String(chs, 0, count);
        }
    }

    /**
     * 是否含有字符串"["
     */
    public static boolean isLeftBracket(String str) {
        return LEFT_BRACKET.equals(str);
    }

    /**
     * 字符串按固定长度拆分
     */
    public static List<String> splitByFixLength(String data, int splitLen) {
        int dataLen = data.length();
        List<String> splitData = new ArrayList<>();
        for (int i = 0; i < dataLen; i += splitLen) {
            if (i + splitLen > dataLen) {
                splitLen = dataLen - i;
            }
            splitData.add(data.substring(i, i + splitLen));
        }
        return splitData;
    }

    /**
     * 删除字符串中的某字符
     */
    public static String deleteStr(String str, String delStr) {
        return str.replace(delStr, "");
    }

    /**
     * 删除字符串中的某字符
     */
    public static String deleteStr(String str, String... delStr) {
        for (String del : delStr) {
            str = str.replace(del, "");
        }
        return str;
    }
}
