package com.ht.cloud;

import cn.hutool.core.io.FileUtil;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.dataHandler.DataTransmissionDataHandler;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-03-15
 **/

@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatDataTransmissionApplicationTests {
    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    @Autowired
    private DataTransmissionController dataTransmissionController;

    @Test
    public void extractAisData() throws Exception {
        String outputFilePath = "E:\\Download\\output.dec";

        byte[] fileBytes = FileUtil.readBytes("E:\\Download\\HN0102_20220302225159_ZW_04.dec");
        String fileHex = HexUtil.bytesToHex(fileBytes);

        /* 原始帧提取 */
        List<String> aisFrameList = new ArrayList<>();
        Matcher matcher = RegexUtil.getMatcher("B87E(.*?)7E7EB87E", fileHex);
        while (matcher.find()) {
            aisFrameList.add(matcher.group());
        }

        /* 原始帧处理 */
        List<String> processedFrameList = new ArrayList<>();
        aisFrameList.forEach(aisFrame -> {
            Matcher frameMatcher = RegexUtil.getMatcher("B87E(.{2})(.{12})(.*?)7E7EB87E", aisFrame);
            if (frameMatcher.find()) {
                String channelCode = frameMatcher.group(1);
                String satelliteTime = frameMatcher.group(2);
                String data = frameMatcher.group(3);

                /* 数据域按字节高低位反转 */
                String[] splits = StrUtil.split(data, 2);
                String processedData = "";
                for (String split : splits) {
                    String splitBin = HexUtil.hex2Bin(split);
                    processedData += HexUtil.bin2Hex(StrUtil.reverse(splitBin));
                }

                String processedFrame = "B87E" + channelCode + processedData + "7E7EB87E";
                processedFrameList.add(processedFrame);
            }
        });

        FileOutputStream outputStream = new FileOutputStream(outputFilePath, true);
        for (String processedFrame : processedFrameList) {
            if (processedFrame.length() % 2 == 0) {
                if (RegexUtil.getMatcher("B87E(.*?)7E7E", processedFrame).find()) {
                    outputStream.write(HexUtil.hexToBytes(processedFrame.substring(0, processedFrame.length() - 4)));
                }
            }
        }
        outputStream.close();
    }

    @Test
    public void playBackCanData1() throws Exception {
        long satelliteId = 9L;
        String source = "E:\\Download\\03_QX0101_9982108_OP_DTZN_1_B20220325_093000_2453_0001.dat";
        String output = "E:\\Download\\output\\";
        final String token = "qxsjAdmin@2021";
        final String gateWayUrl = "https://backend.satmanager.qxsjcloud.com";

        /* 数传圈次匹配 */
        // BDataTransmissionTask task;
        // String dataTransmissionFileName = new File(source).getName();
        // Matcher taskTimeMatcher = RegexUtil.getMatcher("_SC_(.{8}_.{6})_", dataTransmissionFileName);
        // taskTimeMatcher.find();
        // LocalDateTime taskTime = DateUtil.toLocalDateTime(taskTimeMatcher.group(1), "yyyyMMdd_HHmmss");
        // List<BDataTransmissionTask> taskList = this.dataTransmissionTaskService.lambdaQuery()
        //         .between(BDataTransmissionTask::getScheduledStartTime, taskTime.minusMinutes(60), taskTime.plusMinutes(60))
        //         .list();
        // int taskSize = taskList.size();
        // if (taskSize == 0) {
        //     log.error("匹配不到数传圈次");
        //     return;
        // } else if (taskSize == 1) {
        //     task = taskList.get(0);
        // } else {
        //     task = taskList.stream()
        //             .sorted(Comparator.comparing(e -> Math.abs(Duration.between(e.getScheduledStartTime(), taskTime).getSeconds())))
        //             .collect(Collectors.toList())
        //             .get(0);
        // }

        Long taskId = 1L;
        try {
            new DataTransmissionDataHandler(satelliteId, taskId, source, output).handleFile();
        } catch (Exception e) {
            log.error("数传数据解析失败", e);
        }
        File canFile = new File(output + "CAN数据.dat");

        /* 帧提取 */
        List<String> telemetryFrameList = new ArrayList<>();
        String canHexData = HexUtil.bytesToHex(FileUtil.readBytes(canFile));
        String regex = "(03C000000000C01ACFFC1DB5)(.{2312})(03C0000049)(.{22})";
        Matcher frameMatcher = RegexUtil.getMatcher(regex, canHexData);
        while (frameMatcher.find()) {
            String frameDataTemp = frameMatcher.group();
            StringBuilder builder = new StringBuilder();
            StrUtil.splitByFixLength(frameDataTemp, 32).forEach(temp -> {
                builder.append(temp, 10, 24);
            });
            Matcher telemetryFrameMatcher = RegexUtil.getMatcher("1ACFFC1DB571\\w{1012}", builder.toString());
            if (telemetryFrameMatcher.find()) {
                telemetryFrameList.add(telemetryFrameMatcher.group());
            }
        }

        /* 帧写入到文件 */
        String canFrameFilePath = source.split("\\.")[0] + "_canFrame.dat";
        FileOutputStream canFrameOutputStream = new FileOutputStream(canFrameFilePath, true);
        telemetryFrameList.forEach(frame -> {
            try {
                canFrameOutputStream.write(HexUtil.hexToBytes(frame));
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
        canFrameOutputStream.flush();
        canFrameOutputStream.close();
    }

    @Test
    public void playBackCanData() throws Exception {
        long satelliteId = 11L;
        String source = "E:\\Download\\MD0101_21551832_SC_20220328_042536_00000_0001.dat";
        String output = "E:\\Download\\output\\";
        final String token = "qxsjAdmin@2021";
        final String gateWayUrl = "https://backend.satmanager.qxsjcloud.com";

        /* 数传圈次匹配 */
        BDataTransmissionTask task;
        String dataTransmissionFileName = new File(source).getName();
        Matcher taskTimeMatcher = RegexUtil.getMatcher("_SC_(.{8}_.{6})_", dataTransmissionFileName);
        taskTimeMatcher.find();
        LocalDateTime taskTime = DateUtil.toLocalDateTime(taskTimeMatcher.group(1), "yyyyMMdd_HHmmss");
        List<BDataTransmissionTask> taskList = this.dataTransmissionTaskService.lambdaQuery()
                .between(BDataTransmissionTask::getScheduledStartTime, taskTime.minusMinutes(60), taskTime.plusMinutes(60))
                .list();
        int taskSize = taskList.size();
        if (taskSize == 0) {
            log.error("匹配不到数传圈次");
            return;
        } else if (taskSize == 1) {
            task = taskList.get(0);
        } else {
            task = taskList.stream()
                    .sorted(Comparator.comparing(e -> Math.abs(Duration.between(e.getScheduledStartTime(), taskTime).getSeconds())))
                    .collect(Collectors.toList())
                    .get(0);
        }

        Long taskId = task.getId();
        try {
            new DataTransmissionDataHandler(satelliteId, taskId, source, output).handleFile();
        } catch (Exception e) {
            log.error("数传数据解析失败", e);
        }
        File canFile = new File(output + "CAN数据.dat");

        /* 帧提取 */
        List<String> telemetryFrameList = new ArrayList<>();
        String canHexData = HexUtil.bytesToHex(FileUtil.readBytes(canFile));
        String regex = "(03C000000000C01ACFFC1DB5)(.{2312})(03C0000049)(.{22})";
        Matcher frameMatcher = RegexUtil.getMatcher(regex, canHexData);
        while (frameMatcher.find()) {
            String frameDataTemp = frameMatcher.group();
            StringBuilder builder = new StringBuilder();
            StrUtil.splitByFixLength(frameDataTemp, 32).forEach(temp -> {
                builder.append(temp, 10, 24);
            });
            Matcher telemetryFrameMatcher = RegexUtil.getMatcher("1ACFFC1DB571\\w{1012}", builder.toString());
            if (telemetryFrameMatcher.find()) {
                telemetryFrameList.add(telemetryFrameMatcher.group());
            }
        }

        /* 帧写入到文件 */
        String canFrameFilePath = source.split("\\.")[0] + "_canFrame.dat";
        FileOutputStream canFrameOutputStream = new FileOutputStream(canFrameFilePath, true);
        telemetryFrameList.forEach(frame -> {
            try {
                canFrameOutputStream.write(HexUtil.hexToBytes(frame));
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
        canFrameOutputStream.flush();
        canFrameOutputStream.close();

        /* 文件上传到OBS */
        File canFrameFile = new File(canFrameFilePath);
        HWOBSUtil.multipartUpload("qxsjcloud", canFrameFile.getName(), canFrameFile);

        /* 调用线上一键回灌接口 */
        // String url = String.format("%s/sat-telemetry/telemetryFrame/playBackObsDat", gateWayUrl);
        //
        // MultiValueMap<String, String> map = new LinkedMultiValueMap<>();
        // map.add("satelliteId", String.valueOf(satelliteId));
        // map.add("obsFilePath", canFrameFile.getName());
        // map.add("telemetryPlanId", String.valueOf(taskId));
        // map.add("interval", String.valueOf(0));
        //
        // HttpHeaders headers = new HttpHeaders();
        // headers.add("Authorization", token);
        // HttpEntity<Object> request = new HttpEntity<>(map, headers);
        //
        // RestTemplate restTemplate = new RestTemplate();
        // restTemplate.postForObject(url, request, CommonResponse.class);
    }

    @Test
    public void test() {
        String source = "E:\\Download\\test.dat";
        String output = "E:\\Download\\output\\";
        try {
            new DataTransmissionDataHandler(11L, null, source, output)
                    .handleFile();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
