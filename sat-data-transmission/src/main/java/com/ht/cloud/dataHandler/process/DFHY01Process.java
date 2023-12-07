package com.ht.cloud.dataHandler.process;

import com.ht.cloud.model.entity.BPackageData;
import com.ht.cloud.utils.ByteUtil;
import com.ht.cloud.utils.FileUtil;
import com.ht.cloud.utils.RegexUtil;
import lombok.Builder;
import lombok.Data;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;

/**
 * @program: sat-manager-cloud
 * @description: 东方慧眼01星数传数据处理逻辑
 * @author: JiachengLai
 * @create: 2023-12-07
 **/
public class DFHY01Process {

    public static void main(String[] args) {
        byte[] bytes = FileUtil.readBytes(new File("E:\\output\\RS485数据.dat"));
        String hex = ByteUtil.toHex(bytes);
        extractGnssMeasurementPackages(hex);
        extractGyroMeasurementFrames(hex);
        extractStarSensorRawMeasurementFrames(hex);
        extractStarAttitudeDataFrames(hex);
    }


    /**
     * 从原始数传数据中提取测量数据包
     *
     * @param rawData 原始数传数据
     * @return 提取出的测量数据包
     */
    public static List<BPackageData> extractGnssMeasurementPackages(String rawData) {
        // 测量数据帧匹配
        String frameRegex = "(AA)(55)(11)(BB)(0000)(01)(.{4})(.*?)(66)(44)(12)";
        List<String> frames = RegexUtil.getAll(frameRegex, rawData);

        if (frames.isEmpty()) {
            return new ArrayList<>();
        }

        /* 测量数据包匹配 */
        List<BPackageData> packageDataList = new ArrayList<>();
        String pkgRegex = "(10)(E1|E2|F1|F3)(.{2})(0C)(.{8})(.{16})(.*?)(10)(03)";
        frames.forEach(frame -> {
            Matcher pkgMatcher = RegexUtil.getMatcher(pkgRegex, frame);
            if (!pkgMatcher.find()) {
                return;
            }
            // 包分类逻辑
        });
        return packageDataList;
    }


    /**
     * 从原始数传数据中提取三轴光纤陀螺原始测量数据包
     *
     * @param rawData 原始数传数据
     * @return 提取出的测量数据包
     */
    public static List<BPackageData> extractGyroMeasurementFrames(String rawData) {
        // 数据帧匹配
        String frameRegex = "(0802C0)(11|12)(.{4})(.{4})(.*?)(FAFAFAFA)(1111|1212)";
        List<String> frames = RegexUtil.getAll(frameRegex, rawData);

        if (frames.isEmpty()) {
            return new ArrayList<>();
        }

        /* 筛选包并拼接包数据域 */
        // 校验 & 归类
        List<GyroMeasurementFrame> packageAList = new ArrayList<>();
        List<GyroMeasurementFrame> packageBList = new ArrayList<>();
        frames.stream()
                .map(frame -> RegexUtil.getMatcher(frameRegex, frame))
                .filter(Matcher::find)
                .forEach(matcher -> {
                    // 对象封装
                    GyroMeasurementFrame pkg = GyroMeasurementFrame.builder()
                            .packetHeader(matcher.group(1))
                            .packetType(matcher.group(2))
                            .packetLength(matcher.group(3))
                            .packetCount(matcher.group(4))
                            .packetData(matcher.group(5))
                            .packetEndMarker(matcher.group(6))
                            .packetIdentifier(matcher.group(7))
                            .build();
                    // 校验包长度
                    String packetLength = pkg.getPacketLength();
                    String packetData = pkg.getPacketData();
                    String packetEndMarker = pkg.getPacketEndMarker();
                    String packetIdentifier = pkg.getPacketIdentifier();
                    if (!(Long.parseLong(packetLength, 16) << 1 == packetData.length() + packetEndMarker.length() + packetIdentifier.length())) {
                        return;
                    }
                    // 根据包类型归类
                    String packetType = pkg.getPacketType();
                    switch (packetType) {
                        case "11" -> packageAList.add(pkg);
                        case "12" -> packageBList.add(pkg);
                    }
                });

        /* 包数据拼接 */
        StringBuffer packageABuffer = new StringBuffer();
        StringBuffer packageBBuffer = new StringBuffer();
        packageAList.forEach(pkg -> packageABuffer.append(pkg.getPacketData()));
        packageBList.forEach(pkg -> packageBBuffer.append(pkg.getPacketData()));

        /* 匹配数传包 */
        final String pkgRegex = "(14)(01|02)(.{52})(.{2})";
        RegexUtil.getAll(pkgRegex, packageABuffer.toString()).stream().map(e -> {
            // 陀螺A原始测量数据包
            return null;
        });
        RegexUtil.getAll(pkgRegex, packageBBuffer.toString()).stream().map(e -> {
            // 陀螺B原始测量数据包
            return null;
        });
        return null;
    }

    /**
     * 从原始数传数据中提取星敏原始测量数据包。
     *
     * @param rawData 原始数传数据
     * @return 提取出的测量数据包
     */
    public static List<BPackageData> extractStarSensorRawMeasurementFrames(String rawData) {
        final String frameRegex = "(0802C0)(13)(053E)(.{4})(.{848})(.{848})(.{848})(.{848})(FAFAFAFA)(1313)";
        List<BPackageData> startSensorAPackages = new ArrayList<>();
        List<BPackageData> startSensorBPackages = new ArrayList<>();
        List<BPackageData> startSensorCPackages = new ArrayList<>();
        List<BPackageData> startSensorDPackages = new ArrayList<>();
        RegexUtil.getAll(frameRegex, rawData)
                .forEach(frame -> {
                    Matcher matcher = RegexUtil.getMatcher(frameRegex, frame);
                    if (!matcher.find()) {
                        return;
                    }
                    // 星敏A原始测量数据包
                    String startSensorAPkg = matcher.group(5);
                    // 星敏B原始测量数据包
                    String startSensorBPkg = matcher.group(6);
                    // 星敏C原始测量数据包
                    String startSensorCPkg = matcher.group(7);
                    // 星敏D原始测量数据包
                    String startSensorDPkg = matcher.group(8);
                });
        return null;
    }


    /**
     * 从原始数传数据中提取星上姿态数据包
     *
     * @param rawData 原始数传数据
     * @return 提取出的星上姿态数据包
     */
    public static List<BPackageData> extractStarAttitudeDataFrames(String rawData) {
        final String frameRegex = "(0802C0)(14)(00AE)(.{4})(.{336})(FAFAFAFA)(1414)";
        List<BPackageData> packageData = new ArrayList<>();
        RegexUtil.getAll(frameRegex, rawData)
                .forEach(frame -> {
                    Matcher matcher = RegexUtil.getMatcher(frameRegex, frame);
                    if (!matcher.find()) {
                        return;
                    }
                    String pkg = matcher.group(5);
                });
        return null;
    }

    @Data
    @Builder
    public static class GyroMeasurementFrame {
        /**
         * 数据包的主导头
         * 0x0802C0
         */
        private String packetHeader;

        /**
         * 数据包的类型
         * 0x11：三轴陀螺A
         * 0x12：三轴陀螺B
         */
        private String packetType;

        /**
         * 数据包的长度
         * 包长度：N=29*M+6
         * 此处填入除主导头外的有效数据域和包尾字节总和
         */
        private String packetLength;

        /**
         * 数据包的计数
         * 包计数值，0~65535
         */
        private String packetCount;

        /**
         * 数据包的有效数据域
         * 陀螺原始测量数据单帧数据体DATA的定义见表 4-7
         */
        private String packetData;

        /**
         * 数据包的结束标识字
         * 0xFAFAFAFA
         */
        private String packetEndMarker;

        /**
         * 数据包的标识
         * 0x1111：三轴陀螺A
         * 0x1212：三轴陀螺B
         */
        private String packetIdentifier;
    }
}
