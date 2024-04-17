package com.ht.cloud.gnss.entity.bo;

import com.github.liaochong.myexcel.core.DefaultExcelReader;
import com.github.liaochong.myexcel.core.annotation.ExcelColumn;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.gnss.util.MjdUtil;
import com.ht.cloud.model.entity.BParam;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.OrekitUtil;
import com.ht.cloud.utils.TimerUtil;
import lombok.Data;
import lombok.experimental.Accessors;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.jfree.data.xy.XYSeries;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.frames.Transform;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import org.orekit.utils.IERSConventions;
import org.orekit.utils.PVCoordinates;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description: GNSS导航数据
 * @author: JiachengLai
 * @create: 2024-03-06
 **/
@Data
@Accessors(chain = true)
public class GnssData {

    /**
     * YS001 绝对定位时间整秒
     */
    @ExcelColumn(index = 0)
    public Long sec;

    /**
     * 地固系位置X轴分量
     */
    @ExcelColumn(index = 1)
    public Double fx;

    /**
     * 地固系位置Y轴分量
     */
    @ExcelColumn(index = 2)
    public Double fy;

    /**
     * 地固系位置Y轴分量
     */
    @ExcelColumn(index = 3)
    public Double fz;

    /**
     * 地固系速度X轴分量
     */
    @ExcelColumn(index = 4)
    public Double fvx;

    /**
     * 地固系速度Y轴分量
     */
    @ExcelColumn(index = 5)
    public Double fvy;

    /**
     * 地固系速度Z轴分量
     */
    @ExcelColumn(index = 6)
    public Double fvz;

    /**
     * 定位有效标识
     */
    @ExcelColumn(index = 8)
    public Integer valid;

    /**
     * 星上时间（UTC+8）
     */
    public LocalDateTime satelliteTime;

    /**
     * GNSS时间（UTC+8）
     */
    public LocalDateTime gnssTime;

    /**
     * 相邻GNSS数据点之间的时间间隔，dsec=sec(current)-sec(previous)
     */
    public Long secDifference;

    /**
     * GNSS数据来源（0-北斗；1-GPS；）
     */
    private Integer gnssDataSource;

    /**
     * GPS可用星数，表示当前能够接收到的GPS卫星的数量。
     * 这个数值通常用于衡量GPS信号的质量和定位精度。
     */
    private int gpsAvailableSatellites;

    /**
     * 北斗可用星数，表示当前能够接收到的北斗卫星系统中的卫星数量。
     * 北斗系统是中国的卫星导航系统，它提供与GPS相似的定位服务，但使用不同的卫星和技术标准。
     */
    private int beidouAvailableSatellites;

    /**
     * 修正儒略日期
     */
    public Double mjdUtc;

    /**
     * 数据合规标志（true-合规；false-不合规）
     */
    public Boolean validFlag = true;

    /**
     * 数据不合规原因
     */
    public String invalidReason;

    /**
     * ECI坐标系中的位置X轴分量
     */
    public Double ix;

    /**
     * ECI坐标系中的位置Y轴分量
     */
    public Double iy;

    /**
     * ECI坐标系中的位置Z轴分量
     */
    public Double iz;

    /**
     * ECI坐标系中的速度X轴分量
     */
    public Double ivx;

    /**
     * ECI坐标系中的速度Y轴分量
     */
    public Double ivy;

    /**
     * ECI坐标系中的速度Z轴分量
     */
    public Double ivz;

    /**
     * 读取xlsx构建GNSS列表
     */
    public static List<GnssData> loadGnssData(String filePath) {
        TimerUtil.timer("读取GNSS数据");
        File xlsxFile = new File(filePath);
        List<GnssData> gnssDataList = DefaultExcelReader.of(GnssData.class)
                .sheet(0) // 0代表第一个，如果为0，可省略该操作，也可sheet("名称")读取
                .startSheet(sheet -> System.out.println(sheet.getSheetName())) // 在开始读取sheet前执行指定操作
                .read(xlsxFile);
        TimerUtil.timer("读取GNSS数据");
        return gnssDataList;
    }

    /**
     * 读取xlsx构建GNSS列表
     */
    public static List<GnssData> loadGnssData(List<BParam> params, List<Map<String, Object>> paramDataMap) {
        TimerUtil.timer("读取GNSS数据");
        // 获取卫星与基准时间
        Long satelliteId = params.get(0).getSatelliteId();
        BSatellite satellite = CacheManager.getSatellite(satelliteId);
        LocalDateTime baseTime = satellite.getBaseTime().plusHours(8);

        Map<String, String> paramNameIdMap = params.stream().collect(Collectors.toMap(BParam::getParaName, e -> e.getId().toString()));
        List<GnssData> gnssDataList = new ArrayList<>();
        paramDataMap.forEach(map -> {
            GnssData gnssData = new GnssData();
            gnssData.satelliteTime = DateUtil.toLocalDateTime(map.get("satelliteTime").toString());
            gnssData.sec = Long.parseLong(((Map) map.get(paramNameIdMap.get("绝对定位时间整秒"))).get("paramValueDetail").toString());
            gnssData.gnssTime = baseTime.plusSeconds(gnssData.sec);
            gnssData.fx = Double.parseDouble(((Map) map.get(paramNameIdMap.get("卫星位置X方向"))).get("paramValueDetail").toString());
            gnssData.fy = Double.parseDouble(((Map) map.get(paramNameIdMap.get("卫星位置Y方向"))).get("paramValueDetail").toString());
            gnssData.fz = Double.parseDouble(((Map) map.get(paramNameIdMap.get("卫星位置Z方向"))).get("paramValueDetail").toString());
            gnssData.fvx = Double.parseDouble(((Map) map.get(paramNameIdMap.get("卫星速度X方向"))).get("paramValueDetail").toString());
            gnssData.fvy = Double.parseDouble(((Map) map.get(paramNameIdMap.get("卫星速度Y方向"))).get("paramValueDetail").toString());
            gnssData.fvz = Double.parseDouble(((Map) map.get(paramNameIdMap.get("卫星速度Z方向"))).get("paramValueDetail").toString());
            gnssData.valid = Integer.parseInt(((Map) map.get(paramNameIdMap.get("D14：定位状态"))).get("paramValueDetail").toString().substring(0, 1));
            gnssData.gnssDataSource = Integer.parseInt(((Map) map.get(paramNameIdMap.get("D15：定位、时间来源"))).get("paramValueDetail").toString().substring(0, 1));
            gnssData.beidouAvailableSatellites = Integer.parseInt(((Map) map.get(paramNameIdMap.get("D11～D8：北斗可用星数"))).get("paramValueDetail").toString());
            gnssData.gpsAvailableSatellites = Integer.parseInt(((Map) map.get(paramNameIdMap.get("D7～D4：GPS可用星数"))).get("paramValueDetail").toString());
            gnssDataList.add(gnssData);
        });
        TimerUtil.timer("读取GNSS数据");
        return gnssDataList;
    }

    /**
     * 对GNSS数据进行预处理，包括计算基准时间间隔、基准参数的提取和剔除无效或脏数据。
     *
     * @param gnssDataList 待处理的GNSS数据列表
     * @return 经过预处理的GNSS数据列表
     */
    public static List<GnssData> preprocessGnssData(List<GnssData> gnssDataList) {
        // 获取数据采集的基准时间频率
        TimerUtil.timer("读取数据采集的基准时间频率");
        long baseTimeGap = GnssData.findMostCommonTimeInterval(gnssDataList);
        TimerUtil.timer("读取数据采集的基准时间频率");

        /* 标记无效数据与脏数据 */
        // 提取基准地心距离、地心速度与星时秒
        TimerUtil.timer("提取基准地心距离、地心速度与星时秒");
        Double[] baseParameters = GnssData.calculateBaseParameters(gnssDataList, baseTimeGap);
        double basePos = baseParameters[0]; // 基准地心距离
        double baseVel = baseParameters[1]; // 地心速度
        double baseSec = baseParameters[2]; // 星时秒
        TimerUtil.timer("提取基准地心距离、地心速度与星时秒");
        // 根据提取的基准数值标记无效数据
        TimerUtil.timer("剔除无效数据（无效、超范围、超时）");
        GnssData.markInvalidData(gnssDataList, basePos, baseVel, baseSec);
        TimerUtil.timer("剔除无效数据（无效、超范围、超时）");

        /* 标记没有按递增顺序排列的数据点 */
        TimerUtil.timer("循环剔除所有时间戳没有按递增顺序排列的数据点");
        gnssDataList = GnssData.cleanNonSequentialTimestampData(gnssDataList);
        TimerUtil.timer("循环剔除所有时间戳没有按递增顺序排列的数据点");

        TimerUtil.timer("GNSS接收机复位后截断2个数据点");
        gnssDataList = GnssData.cleanGnssResetData(gnssDataList);
        TimerUtil.timer("GNSS接收机复位后截断2个数据点");

        return gnssDataList;
    }


    /**
     * 计算并返回最常见的时间间隔
     *
     * @param gnssDataList GNSS数据列表
     * @return 最常见的时间间隔
     */
    public static long findMostCommonTimeInterval(List<GnssData> gnssDataList) {
        // 使用并行流处理大数据集时，确保线程安全，使用ConcurrentHashMap
        Map<Long, Integer> timeIntervalFrequency = new ConcurrentHashMap<>();

        // 并行流处理每个元素，计算时间间隔并更新频率
        gnssDataList.stream().reduce((previous, current) -> {
            long timeInterval = current.sec - previous.sec;
            timeIntervalFrequency.merge(timeInterval, 1, Integer::sum);
            return current;
        });

        // 使用并行流找出最常见的时间间隔
        return timeIntervalFrequency.entrySet().parallelStream()
                .max(Map.Entry.comparingByValue())
                .get()
                .getKey();
    }

    /**
     * 计算基准地心距离、地心速度与星时秒
     *
     * @param gnssDataList GNSS数据列表
     * @return 包含基准地心距离、地心速度与星时秒的数组
     */
    public static Double[] calculateBaseParameters(List<GnssData> gnssDataList, Long mostCommonTimeInterval) {
        int consecutiveIntervalCount = 0;
        Double basePos = null;
        Double baseVel = null;
        Double baseSec = null;

        // 仅在列表中至少有11个数据点时开始查找连续8秒间隔
        for (int i = 1; i < gnssDataList.size(); i++) {
            long previousSec = gnssDataList.get(i - 1).sec;
            long currentSec = gnssDataList.get(i).sec;
            if (currentSec - previousSec == mostCommonTimeInterval) {
                consecutiveIntervalCount++;
                if (consecutiveIntervalCount >= 10) { // 找到10个连续的8秒间隔
                    GnssData baseData = gnssDataList.get(i - 1);
                    basePos = Math.sqrt(Math.pow(baseData.fx, 2) + Math.pow(baseData.fy, 2) + Math.pow(baseData.fz, 2));
                    baseVel = Math.sqrt(Math.pow(baseData.fvx, 2) + Math.pow(baseData.fvy, 2) + Math.pow(baseData.fvz, 2));
                    baseSec = Double.valueOf(baseData.sec);
                    break; // 跳出循环
                }
            } else {
                consecutiveIntervalCount = 0; // 重置连续计数
            }
        }

        if (basePos == null) {
            throw new RuntimeException("找不到11个连续的8秒间隔数据点");
        }

        return new Double[]{basePos, baseVel, baseSec};
    }

    /**
     * 标记不合规的GNSS数据（无效、超范围、超时）
     *
     * @param gnssDataList GNSS数据列表
     * @param basePos      基准地心距离
     * @param baseVel      基准地心速度
     * @param baseSec      基准星时秒
     */
    public static void markInvalidData(List<GnssData> gnssDataList, double basePos, double baseVel, double baseSec) {
        gnssDataList.forEach(gnssData -> {
            // 初始假设数据为合规
            gnssData.validFlag = true;
            gnssData.invalidReason = null;

            // 检查无效定位数据（0-无效；1-有效）
            if (gnssData.getValid() == 0) {
                gnssData.validFlag = false;
                gnssData.invalidReason = "定位有效标识为[无效]";
                return;
            }

            // 判断北斗可用星数
            if (gnssData.getGnssDataSource() == 0 & gnssData.getBeidouAvailableSatellites() < 5) {
                gnssData.validFlag = false;
                gnssData.invalidReason = String.format("定位、时间来源[BD]，但北斗可用星数[%s]小于预设值5", gnssData.getBeidouAvailableSatellites());
                return;
            }

            // 判断GPS可用星数
            if (gnssData.getGnssDataSource() == 1 & gnssData.getGpsAvailableSatellites() < 5) {
                gnssData.validFlag = false;
                gnssData.invalidReason = String.format("定位、时间来源[GPS]，但GPS可用星数[%s]小于预设值5", gnssData.getGpsAvailableSatellites());
                return;
            }

            // 计算地心距和地心速度
            double currentDistance = Math.sqrt(Math.pow(gnssData.fx, 2) + Math.pow(gnssData.fy, 2) + Math.pow(gnssData.fz, 2));
            double currentVelocity = Math.sqrt(Math.pow(gnssData.fvx, 2) + Math.pow(gnssData.fvy, 2) + Math.pow(gnssData.fvz, 2));

            // 检查地心距、地心速度远离基准值的数据点（±50km & ±550m/s,应考虑偏心率设置这两个阈值）
            if (currentDistance > (basePos + 50000) || currentDistance < (basePos - 50000)) {
                gnssData.validFlag = false;
                gnssData.invalidReason = String.format("数据地心距[%s]超出基准值[%s]±50km", currentDistance, basePos);
                return;
            }
            if (currentVelocity > (baseVel + 50) || currentVelocity < (baseVel - 50)) {
                gnssData.validFlag = false;
                gnssData.invalidReason = String.format("数据地心速度[%s]超出基准值[%s]±50m/s", currentVelocity, baseVel);
                return;
            }

            // 检查星时秒远离基准值的数据点，检查当前数据点的星时秒是否超出了基准秒数加减十天的范围
            long currentSec = gnssData.sec;
            if (Math.abs(currentSec - baseSec) > 86400 * 10) {
                gnssData.validFlag = false;
                gnssData.invalidReason = String.format("当前数据点的星时秒[%s]超出基准秒数[{}]加减十天的范围", currentSec, baseSec);
                return;
            }
        });
    }

    /**
     * 清理列表中所有时间戳没有按递增顺序排列的数据点，并为不合规的数据点标记原因。
     * <p>
     * 此方法在发现时间戳不递增的数据点时，会同时标记当前数据点和上一个数据点为不合规，
     * 并在后续迭代中忽略这些已标记为不合规的数据点。该过程会重复执行，直到没有新的数据点
     * 被标记为不合规，以确保最终的数据列表中的时间戳是按递增顺序排列的。
     *
     * @param gnssDataList 原始GNSS数据列表
     * @return 经过处理，标记了不合规数据点及原因的GNSS数据列表
     */
    public static List<GnssData> cleanNonSequentialTimestampData(List<GnssData> gnssDataList) {
        boolean hasErrors;
        do {
            hasErrors = false; // 重置错误标志
            int lastValidIndex = -1; // 保持上一个合规数据点的索引，初始值设为-1表示尚未找到

            for (int i = 0; i < gnssDataList.size(); i++) {
                GnssData currentData = gnssDataList.get(i);
                if (!currentData.validFlag) {
                    // 如果当前数据点已被标记为不合规，则跳过
                    continue;
                }

                if (lastValidIndex != -1 && currentData.sec <= gnssDataList.get(lastValidIndex).sec) {
                    // 当前数据点和上一个合规数据点的时间戳不递增
                    currentData.validFlag = false; // 标记当前数据点为不合规
                    currentData.invalidReason = String.format("YS001_绝对定位时间整秒时间戳不是递增的，上一数据时间[%s]，当前数据时间[%s]", gnssDataList.get(lastValidIndex).sec, currentData.sec);
                    gnssDataList.get(lastValidIndex).validFlag = false; // 同时标记上一个合规数据点为不合规
                    gnssDataList.get(lastValidIndex).invalidReason = String.format("YS001_绝对定位时间整秒时间戳不是递增的，上一数据时间[%s]，当前数据时间[%s]", gnssDataList.get(lastValidIndex).sec, currentData.sec);
                    hasErrors = true; // 发现错误，将需要再次检查
                } else {
                    // 更新最后一个合规数据点的索引
                    lastValidIndex = i;
                }
            }
        } while (hasErrors); // 如果这一轮迭代中标记了数据点为不合规，则再次迭代

        return gnssDataList; // 返回处理后的列表
    }

    /**
     * 清理GNSS数据列表，剔除GNSS接收机复位后的2个数据点。
     *
     * @param gnssDataList 原始GNSS数据列表
     * @return 清理后的GNSS数据列表
     */
    public static List<GnssData> cleanGnssResetData(List<GnssData> gnssDataList) {
        for (int nloop = 0; nloop < 2; nloop++) { // 循环两次，因为可能需要迭代清理
            GnssData previousData = null;
            for (GnssData data : gnssDataList) {
                if (previousData != null) {
                    // 计算当前数据点与前一个数据点的时间差
                    long timeDiff = data.sec - previousData.sec;
                    if (timeDiff > 30) { // 如果时间差大于30秒，则进行标记
                        data.validFlag = false; // 将validFlag置为false表示数据不合规
                        data.invalidReason = String.format("前一数据YS001_绝对定位时间整秒[%s],当前数据YS001_绝对定位时间整秒[%s]，GNSS接收机复位后两个数据点被剔除", previousData.sec, data.sec);
                    }
                }
                previousData = data;
            }
        }
        return gnssDataList;
    }

    /**
     * 计算并返回GNSS数据中每个点与其前一个点之间的时间差。
     *
     * @param gnssDataList 包含GNSS数据的列表
     * @return 包含时间差的列表
     */
    public static List<Long> calculateTimeDifferences(List<GnssData> gnssDataList) {
        gnssDataList.get(0).setSecDifference(0L);

        // 用于存储时间差的列表
        List<Long> timeDifferences = new ArrayList<>();

        // 从第二个元素开始遍历，以便能够与前一个元素进行比较
        for (int i = 1; i < gnssDataList.size(); i++) {
            GnssData currentGnssData = gnssDataList.get(i);
            // 计算当前元素与前一个元素的时间差
            long difference = currentGnssData.sec - gnssDataList.get(i - 1).sec;
            // 将时间差设置到当前元素
            currentGnssData.setSecDifference(difference);
            // 将时间差添加到列表中
            timeDifferences.add(difference);
        }

        return timeDifferences;
    }

    /**
     * 绘制GNSS数据的地固系位置和速度图表。
     *
     * @param gnssDataList 包含GNSS数据的列表
     */
    public static void plotGnssData(List<GnssData> gnssDataList) {
        // 创建数据序列
        XYSeries seriesPosition = new XYSeries("地固系位置");
        XYSeries seriesVelocity = new XYSeries("地固系速度");
        XYSeries seriesDsec = new XYSeries("时间差");

        for (int i = 0; i < gnssDataList.size(); i++) {
            GnssData data = gnssDataList.get(i);
            double position = Math.sqrt(data.fx * data.fx + data.fy * data.fy + data.fz * data.fz);
            double velocity = Math.sqrt(data.fvx * data.fvx + data.fvy * data.fvy + data.fvz * data.fvz);

            seriesPosition.add((double) data.sec, position);
            seriesVelocity.add((double) data.sec, velocity);
            if (i > 0) {
                // 对于第三张图，确保已计算时间差并存储在列表中
                long dsec = data.sec - gnssDataList.get(i - 1).sec;
                seriesDsec.add((data.sec - gnssDataList.get(1).sec) / 86400.0 * 15, dsec);
            }
        }

        // 创建图表
        // JFreeChartUtil.plot("地固系位置", "时间(sec)", "位置", seriesPosition);
        // JFreeChartUtil.plot("地固系速度", "时间(sec)", "速度", seriesVelocity);
        // JFreeChartUtil.plot("时间差", "时间变化(天)", "时间差(sec)", seriesDsec);

    }

    /**
     * 绘制半长轴瞬根随时间变化的图表。
     *
     * @param gnssDataList 包含GNSS数据的列表
     * @param cirDataList  包含CirData数据的列表
     */
    public static void plotSemiMajorAxis(List<GnssData> gnssDataList, List<CirData> cirDataList) {
        XYSeries series = new XYSeries("半长轴瞬根");
        for (int i = 0; i < gnssDataList.size(); i++) {
            GnssData gnssData = gnssDataList.get(i);
            CirData cirData = cirDataList.get(i); // 假设cirDataList与gnssDataList具有相同的索引对应
            double time = gnssData.mjdUtc - gnssDataList.get(0).mjdUtc;
            series.add(time, cirData.semiMajorAxis);
        }
        // JFreeChartUtil.plot("半长轴瞬根", "时间/天", "半长轴瞬根/m", series);
    }

    /**
     * 绘制偏心率瞬根随时间变化的图表。
     *
     * @param gnssDataList 包含GNSS数据的列表
     * @param cirDataList  包含CirData数据的列表
     */
    public static void plotEccentricity(List<GnssData> gnssDataList, List<CirData> cirDataList) {
        XYSeries series = new XYSeries("偏心率瞬根");
        for (int i = 0; i < gnssDataList.size(); i++) {
            GnssData gnssData = gnssDataList.get(i);
            CirData cirData = cirDataList.get(i); // 假设cirDataList与gnssDataList具有相同的索引对应
            double time = gnssData.mjdUtc - gnssDataList.get(0).mjdUtc;
            double eccentricityRoot = Math.sqrt(Math.pow(cirData.eccentricityX, 2) + Math.pow(cirData.eccentricityY, 2));
            series.add(time, eccentricityRoot);
        }
        // JFreeChartUtil.plot("偏心率瞬根图", "时间/天", "偏心率瞬根/NaN", series);
    }

    /**
     * 绘制倾角瞬根随时间变化的图表。
     *
     * @param gnssDataList 包含GNSS数据的列表
     * @param cirDataList  包含CirData数据的列表
     */
    public static void plotInclination(List<GnssData> gnssDataList, List<CirData> cirDataList) {
        XYSeries series = new XYSeries("倾角瞬根");
        for (int i = 0; i < gnssDataList.size(); i++) {
            GnssData gnssData = gnssDataList.get(i);
            CirData cirData = cirDataList.get(i); // 假设cirDataList与gnssDataList具有相同的索引对应
            double time = gnssData.mjdUtc - gnssDataList.get(0).mjdUtc;
            double inclinationRoot = Math.toDegrees(cirData.inclination);
            series.add(time, inclinationRoot);
        }
        // JFreeChartUtil.plot("倾角瞬根", "时间/天", "倾角瞬根/deg", series);
    }

    /**
     * 绘制升交点赤经瞬根随时间变化的图表。
     *
     * @param gnssDataList 包含GNSS数据的列表
     * @param cirDataList  包含CirData数据的列表
     */
    public static void plotRaan(List<GnssData> gnssDataList, List<CirData> cirDataList) {
        XYSeries series = new XYSeries("升交点赤经瞬根");
        for (int i = 0; i < gnssDataList.size(); i++) {
            GnssData gnssData = gnssDataList.get(i);
            CirData cirData = cirDataList.get(i); // 假设cirDataList与gnssDataList具有相同的索引对应
            double time = gnssData.mjdUtc - gnssDataList.get(0).mjdUtc;
            double raanRoot = Math.toDegrees(cirData.raan);
            series.add(time, raanRoot);
        }
        // JFreeChartUtil.plot("升交点赤经瞬根", "时间/天", "升交点赤经瞬根/deg", series);
    }

    /**
     * 绘制纬度幅角瞬根随时间变化的图表。
     *
     * @param gnssDataList 包含GNSS数据的列表
     * @param cirDataList  包含CirData数据的列表
     */
    public static void plotArgumentOfLatitude(List<GnssData> gnssDataList, List<CirData> cirDataList) {
        XYSeries series = new XYSeries("纬度幅角瞬根");
        for (int i = 0; i < gnssDataList.size(); i++) {
            GnssData gnssData = gnssDataList.get(i);
            CirData cirData = cirDataList.get(i); // 假设cirDataList与gnssDataList具有相同的索引对应
            double time = gnssData.mjdUtc - gnssDataList.get(0).mjdUtc;
            double argumentOfLatitudeRoot = Math.toDegrees(cirData.meanArgumentOfLatitude);
            series.add(time, argumentOfLatitudeRoot);
        }
        // JFreeChartUtil.plot("纬度幅角瞬根", "时间/天", "纬度幅角瞬根/deg", series);
    }

    /**
     * 直接使用orkeit实现将地球固定坐标系（ECEF）中的位置和速度转换为地球固定惯性坐标系（ECI）中的位置和速度。
     *
     * @param measurementData GNSS测量数据
     * @return 地球中心惯性坐标系（ECI）下的位置和速度，单位：米和米/秒
     */
    public static GnssData transformEcefToEci(GnssData measurementData) {
        // 初始化Orekit库。
        OrekitUtil.init();

        // 设置基准时间，并根据测量数据中的秒数偏移量计算目标日期。
        AbsoluteDate baseTime = new AbsoluteDate("2017-01-01T00:00:00.000", TimeScalesFactory.getUTC());
        AbsoluteDate date = baseTime.shiftedBy(measurementData.sec);

        // 获取ECEF（地球固定坐标系）和ECI（地球中心惯性坐标系）的参考框架。
        Frame ecefFrame = FramesFactory.getITRF(IERSConventions.IERS_2010, true);
        Frame eciFrame = FramesFactory.getEME2000();

        // 计算从ECEF到ECI坐标系的转换。
        Transform ecefToEciTransform = ecefFrame.getTransformTo(eciFrame, date);

        // 使用测量数据中的位置和速度创建ECEF坐标系下的PVCoordinates对象。
        PVCoordinates pvEcef = new PVCoordinates(
                new Vector3D(measurementData.fx, measurementData.fy, measurementData.fz),
                new Vector3D(measurementData.fvx, measurementData.fvy, measurementData.fvz));

        // 执行坐标系转换，得到ECI坐标系下的位置和速度。
        PVCoordinates pvEci = ecefToEciTransform.transformPVCoordinates(pvEcef);

        // 提取ECI坐标系下的位置和速度，更新到测量数据对象中。
        Vector3D rECI = pvEci.getPosition();
        measurementData.ix = rECI.getX();
        measurementData.iy = rECI.getY();
        measurementData.iz = rECI.getZ();

        Vector3D vECI = pvEci.getVelocity();
        measurementData.ivx = vECI.getX();
        measurementData.ivy = vECI.getY();
        measurementData.ivz = vECI.getZ();

        // 计算并更新当前数据点的修正朱利安日期（MJD_UTC）。
        double mjdStart = MjdUtil.calculateMJD(2017, 1, 1, 0, 0, 0);
        measurementData.mjdUtc = mjdStart + measurementData.sec / 86400.0;

        return measurementData;
    }

    public static void main(String[] args) {
        List<GnssData> gnssDataList = loadGnssData("D:/gnss/TM02_20230324000000-20230430000000.xlsx");
        System.out.println();
    }
}
