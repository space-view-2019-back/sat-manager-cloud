package com.ht.cloud.utils;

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
}
