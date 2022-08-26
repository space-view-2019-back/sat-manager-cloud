package com.ht.cloud;

import cn.hutool.extra.ftp.AbstractFtp;
import cn.hutool.extra.ftp.FtpMode;
import com.ht.cloud.bo.CommonResponse;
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
import com.ht.cloud.vo.TelemetryParseConfig;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.io.*;
import java.time.LocalDateTime;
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
    public void test() {
        FramePlayBackConfig config = new FramePlayBackConfig();
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(8L, LocalDateTime.now(), true, true, true, false);
        config.setSatelliteId(8L);
        config.setHexData("1ACFFC1DB5130A86B7DA036F3AC3F00001080039C0F000010B034F000FDB96E74A43057D0DF2CAE9EF02D305D7191946D73D98AFB74E27C9174AD70957BF2809D70977A977A977F65789D789578957895789576FD709D6F9A1D8DD8C01E647E84296489648964809C4CEF109FFF65E85C908D6085D0958015A00CA9B449B454BC676A374BF6E518F516ED108D60BD7A91714D709E51DD7A4349AD73BF82CBFAE74AD73944A94D709CD547FA17912F700D500DE528C5DE76AFF5C7910F706DA028D30FD48FD33FE1DD773B96FD1E1B109D3CEF009E70CD70A28F7D708D70ED71B28F78EEFD9FC3394F9EE4EF7D821E02ED7082894D7095ACBD70A28F7D708D70ED71B28F7DC0AD72D00B2D7493B3DCC1B4D31954E091380E9D16D847CD7452F90D674582FF517E502D610E9168603DD17C913DC08D837C258DD03D709D709D709D709D709D709D7C9D709C7098709CBF32709DDE6D70BE309D7BFD7BC3737D74500A4D723F309A7D4B709D40D4E09D7C93708D709C6A1D709D709D709D7098009D709D709D709D709D709D709D709D70998D10309E80B704D96A328D7A003DDF1B7094E89F79945090F0BCD0FF731D74B9439E54488A28C77AE0B260FD7C3D709D709D709D709D709D709190351BE0D09E409CF07C709CEC01B09C7B7383239A5F722017BD176D175271D271DD71126ABD719D6E9F7F62849C7F6280957F6E424");
        config.setParseConfig(parseConfig);
        config.setInterval(0);
        CommonResponse<Object> response = ServiceUtil.serviceUtil.gateWayService.playBackString(config);
        if (response.isStatus()) {
            log.info("{}数传帧{}中遥测帧成功发送到遥测解析微服务！！！");
        } else {
            log.error("{}数传帧{}中遥测帧送到遥测解析微服务失败！原因：{}");
        }
    }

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
        TelemetryParseConfig parseConfig = new TelemetryParseConfig(
                1514840777177522177L,
                DateUtil.toLocalDateTime("2022-04-12 23:32:57", "yyyy-MM-dd HH:mm:ss"),
                true, true, true, false);
        config.setSatelliteId(13L);
        config.setBucketName("qxsjcloud");
        config.setObsFilePath("test/02/M&RR_MZ1_遥测_20220412233238_20220412233629.dat");
        config.setParseConfig(parseConfig);
        config.setInterval(0);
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
