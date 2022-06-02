package com.ht.cloud;

import cn.hutool.extra.ftp.AbstractFtp;
import cn.hutool.extra.ftp.FtpMode;
import com.ht.cloud.bo.FramePlayBackConfig;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.dataHandler.DataTransmissionDataHandler;
import com.ht.cloud.entity.BFtpConfig;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.schedule.systemMonitor.bo.ProcessStatus;
import com.ht.cloud.service.IBFtpConfigService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.*;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.regex.Matcher;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-14
 **/

@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class SatCustomized23Tests {
    @Autowired
    private IRedisService redisService;

    @Autowired
    private IBFtpConfigService ftpConfigService;

    @Autowired
    private DataTransmissionController dataTransmissionController;

    @Test
    public void testFtpUpload() {
        File file = new File("E:\\Download\\新建文本文档.txt");
        BFtpConfig ftpConfig = ftpConfigService.lambdaQuery().eq(BFtpConfig::getName, "气象DCS文件上传").one();
        /* 上传数据到FTP */
        AbstractFtp ftp = FtpUtil.createFtp(ftpConfig, FtpMode.Passive);
        ftp.upload(ftpConfig.getUploadPath(), file);
        FtpUtil.close(ftp);
    }

    /**
     * 数传文件处理
     */
    @Test
    public void handleDataTransmissionFile() throws Exception {
        // File scFolder = new File("E:\\Download\\allSCData");
        // String[] scFileNames = scFolder.list();
        // int count = 1;
        // for (String scFileName : scFileNames) {
        //     log.info("当前第{}个文件", count++);
        String source = "E:\\数据处理\\数传帧A_QX0101_9983108_OP_DTZN_1_B20220526_211347_3401_0001.dat";
        String output = "E:\\数据处理\\output\\";
        // new DataTransmissionDataHandler(11L, null, source, output).handleFile();
        dataTransmissionController.handleDataTransmissionFile(8L, null, source);
        // }
    }

    @Test
    public void handleDataTransmissionFileTest() throws Exception {
        File scFolder = new File("E:\\Download\\DCS处理");
        String[] scFileNames = scFolder.list();
        int count = 1;
        for (String scFileName : scFileNames) {
            log.info("当前第{}个文件", count++);
            String source = "E:\\Download\\DCS处理\\" + scFileName;
            dataTransmissionController.handleDataTransmissionFile(8L, null, source);
        }
    }

    /**
     * 23所，系统错误状态上报测试
     */
    @Test
    public void errorPushTest() {
        List<ProcessStatus> processStatuses = new ArrayList<>();
        ProcessStatus processStatus = new ProcessStatus();
        processStatus.setWorkFlow("数传解析服务");
        processStatus.setIsOk(false);
        processStatus.setDesc("sftp连接异常！");
        processStatuses.add(processStatus);

        this.redisService.lPush(RedisGlobalConstant.LIST_SMC_ERROR_LOGS, JacksonUtil.toJsonString(processStatuses));
    }

    @Test
    public void playBackObsDat() {
        FramePlayBackConfig config = new FramePlayBackConfig();
        config.setSatelliteId(13L);
        config.setBucketName("qxsjcloud");
        config.setObsFilePath("test/02/M&RR_MZ1_遥测_20220412233238_20220412233629.dat");
        config.setTelemetryPlanId(1514840777177522177L);
        config.setInsertTime(DateUtil.toLocalDateTime("2022-04-12 23:32:57", "yyyy-MM-dd HH:mm:ss"));
        config.setInterval(0);
        config.setNeedCorrectTime(true);
        config.setSkipDelayedPackage(false);
        ServiceUtil.serviceUtil.gateWayService.playBackObsDat(config);

    }

    /**
     * 从地面站实时数传帧文件中进行数传帧数据提取
     */
    @Test
    public void dataExtract() {
        String[] fileNameList = new String[]{
                "03_QX0101_9982108_OP_DTZN_1_B20220325_093000_2453_0001.dat"
        };

        CountDownLatch countDownLatch = new CountDownLatch(fileNameList.length);
        for (String fileName : fileNameList) {
            CachedThreadPoolSingleton.getInstance().execute(() -> {
                try {
                    // String fileName = "03_QX0101_9982108_OP_DTZN_1_B20211028_210517_116_0001.dat";
                    String inputPath = "E:\\Download\\" + fileName;
                    String outputPath = "E:\\Download\\" + fileName + "S";
                    BufferedInputStream bis = new BufferedInputStream(new FileInputStream(inputPath));
                    BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(outputPath, true));
                    int len;
                    byte[] bytes = new byte[20698];
                    while ((len = bis.read(bytes)) != -1) {
                        String readHex = HexUtil.bytesToHex(bytes);
                        Matcher matcher = RegexUtil.getMatcher("1ACFFC1D44(.{2038})", readHex);
                        while (matcher.find()) {
                            String group = matcher.group();
                            bos.write(HexUtil.hexToBytes(group));
                        }
                    }
                    bos.flush();
                    bis.close();
                    bos.close();
                } catch (Exception e) {
                    log.error("文件" + fileName + "数据提取失败！", e);
                } finally {
                    countDownLatch.countDown();
                }
            });
        }

        try {
            countDownLatch.await();
        } catch (Exception e) {
        }
    }

    @Test
    public void fastExtract() throws Exception {
        String input = "E:\\数据处理\\03_QX0101_9983108_OP_DTZN_1_B20220526_211347_3401_0001.dat";
        String output = "E:\\数据处理\\";
        new DataTransmissionDataHandler(8L, 1441204126280192000L, input, output)
                .fastExtract(8L, input, output + "数传帧.dat");

    }


    public static void main(String[] args) throws Exception {
        String input = "E:\\数据处理\\03_QX0101_9983108_OP_DTZN_1_B20220526_211347_3401_0001.dat";
        String output = "E:\\数据处理\\";
        int start1 = 345012;
        int end1 = 368995;
        int start2 = 382019;
        int end2 = 507830;
        byte[] byteContent = new byte[1024];
        FileInputStream inputStream = new FileInputStream(input);
        int byteIndex;

        FileOutputStream outputStreamA = new FileOutputStream(output + "A.dat");
        FileOutputStream outputStreamB = new FileOutputStream(output + "B.dat");
        int currentLine = 0;
        while ((byteIndex = inputStream.read(byteContent)) != -1) {
            if ((currentLine >= start1 && currentLine <= end1) || (currentLine >= start2 && currentLine <= end2)) {
                outputStreamB.write(byteContent);
            } else {
                outputStreamA.write(byteContent);
            }
            currentLine++;
            byteContent = new byte[1024];
        }
        outputStreamA.flush();
        outputStreamB.flush();
    }
}
