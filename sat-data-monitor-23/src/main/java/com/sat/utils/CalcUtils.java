package com.sat.utils;

import cn.hutool.core.util.NumberUtil;

public class CalcUtils {

    private static double mb_size = 1024.0 * 1024.0;

    public static String getFileMb(long size) {
        return String.format("%.4f MB", NumberUtil.div(size, mb_size));
    }
}
