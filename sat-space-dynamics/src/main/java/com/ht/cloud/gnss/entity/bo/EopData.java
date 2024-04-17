package com.ht.cloud.gnss.entity.bo;

import com.ht.cloud.utils.FileUtil;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.io.File;
import java.util.List;

/**
 * @program: sat-manager-cloud
 * @description: 地球方位参数
 * @author: JiachengLai
 * @create: 2024-03-06
 **/
@Data
@AllArgsConstructor
public class EopData {
    /**
     * # ----------------------------------------------------------------------------------------------------
     * #                    EARTH ORIENTATION PARAMETERS (EOP) DATA
     * # ----------------------------------------------------------------------------------------------------
     * #
     * # See http://celestrak.com/SpaceData/EOP-format.asp for format details.
     * #
     * # ----------------------------------------------------------------------------------------------------
     * #
     * # EOP (IERS) 20 C04 TIME SERIES  (old format)
     * # Description: https://hpiers.obspm.fr/eoppc/eop/eopc04/eopc04.txt
     * # contact: christian.bizouard@obspm.fr
     * #
     * # FORMAT(I4,I3,I3,I6,2F10.6,2F11.7,4F10.6,I4)
     * # ----------------------------------------------------------------------------------------------------
     * #   Date    MJD      x         y       UT1-UTC      LOD       dPsi    dEpsilon     dX        dY    DAT
     * # (0h UTC)           "         "          s          s          "        "          "         "     s
     * # ----------------------------------------------------------------------------------------------------
     * # y4 mm dd nnnnn +n.nnnnnn +n.nnnnnn +n.nnnnnnn +n.nnnnnnn +n.nnnnnn +n.nnnnnn +n.nnnnnn +n.nnnnnn nnn
     * # ----------------------------------------------------------------------------------------------------
     * #
     */

    /**
     * UTC日期（格式：年份后两位、月、日），例如：2004 03 01日表示为y4 mm dd。
     * 年份
     */
    int year;

    /**
     * UTC日期（格式：年份后两位、月、日），例如：2004 03 01日表示为y4 mm dd。
     * 月份
     */
    int month;

    /**
     * UTC日期（格式：年份后两位、月、日），例如：2004 03 01日表示为y4 mm dd。
     * 天数
     */
    int day;

    /**
     * 修正的儒略日（Modified Julian Date, MJD）。
     */
    int mjd;

    /**
     * 地球极点在X方向的位移，单位是弧秒(")。
     */
    double x;

    /**
     * 地球极点在Y方向的位移，单位是弧秒(")。
     */
    double y;

    /**
     * UT1与UTC的差值，单位是秒(s)。
     */
    double UT1_UTC;

    /**
     * 日长度变化（Length of Day, LOD），单位是秒(s)。
     */
    double LOD;

    /**
     * 黄经章动修正量，单位是弧秒(")。
     */
    double dPsi;

    /**
     * 倾斜章动修正量，单位是弧秒(")。
     */
    double dEpsilon;

    /**
     * X方向的自由核章动，单位是弧秒(")。
     */
    double dX;

    /**
     * Y方向的自由核章动，单位是弧秒(")。
     */
    double dY;

    /**
     * ΔAT = TT - UTC，单位是秒(s)。这是国际原子时和协调世界时之间的差值。
     */
    int DAT;

    public static List<EopData> loadEopData(File file) {
        return FileUtil.readUtf8Lines(file)
                .stream()
                .map(line -> {
                    // 解析每一行的数据，这里假设数据是空格分隔的
                    String[] parts = line.trim().split("\\s+");
                    int year = Integer.parseInt(parts[0]);
                    int month = Integer.parseInt(parts[1]);
                    int day = Integer.parseInt(parts[2]);
                    int mjd = Integer.parseInt(parts[3]);
                    double x = Double.parseDouble(parts[4]);
                    double y = Double.parseDouble(parts[5]);
                    double UT1_UTC = Double.parseDouble(parts[6]);
                    double LOD = Double.parseDouble(parts[7]);
                    double dPsi = Double.parseDouble(parts[8]);
                    double dEpsilon = Double.parseDouble(parts[9]);
                    double dX = Double.parseDouble(parts[10]);
                    double dY = Double.parseDouble(parts[11]);
                    int DAT = Integer.parseInt(parts[12]);
                    return new EopData(year, month, day, mjd, x, y, UT1_UTC, LOD, dPsi, dEpsilon, dX, dY, DAT);
                })
                .toList();
    }

    public static List<EopData> loadEopData(String filePath) {
        return FileUtil.readUtf8Lines(filePath)
                .stream()
                .map(line -> {
                    // 解析每一行的数据，这里假设数据是空格分隔的
                    String[] parts = line.trim().split("\\s+");
                    int year = Integer.parseInt(parts[0]);
                    int month = Integer.parseInt(parts[1]);
                    int day = Integer.parseInt(parts[2]);
                    int mjd = Integer.parseInt(parts[3]);
                    double x = Double.parseDouble(parts[4]);
                    double y = Double.parseDouble(parts[5]);
                    double UT1_UTC = Double.parseDouble(parts[6]);
                    double LOD = Double.parseDouble(parts[7]);
                    double dPsi = Double.parseDouble(parts[8]);
                    double dEpsilon = Double.parseDouble(parts[9]);
                    double dX = Double.parseDouble(parts[10]);
                    double dY = Double.parseDouble(parts[11]);
                    int DAT = Integer.parseInt(parts[12]);
                    return new EopData(year, month, day, mjd, x, y, UT1_UTC, LOD, dPsi, dEpsilon, dX, dY, DAT);
                })
                .toList();
    }
}
