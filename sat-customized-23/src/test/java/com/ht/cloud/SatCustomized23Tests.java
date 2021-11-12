package com.ht.cloud;

import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.schedule.systemMonitor.bo.ProcessStatus;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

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
    private DataTransmissionController dataTransmissionController;

    @Test
    public void test1() throws Exception {
        String source = "E:\\Download\\QX0101_21551818_SC_20211101_202922_00000_0001.dat";
        String output = "D:\\home\\land\\qxData\\QX01\\";
        // dataTransmissionController.handleDataTransmissionFile(8L, null, source);
        // new FileDataTransmissionDataHandler(8L, 9999999L, source, output).startHandle();
        dataTransmissionController.handleDataTransmissionFile(8L, 9999999L, source);

    }

    @Test
    public void test2() {
        List<ProcessStatus> processStatuses = new ArrayList<>();
        ProcessStatus processStatus = new ProcessStatus();
        processStatus.setWorkFlow("数传解析服务");
        processStatus.setIsOk(false);
        processStatus.setDesc("sftp连接异常！");
        processStatuses.add(processStatus);

        this.redisService.lPush(RedisGlobalConstant.LIST_SMC_ERROR_LOGS, JacksonUtil.toJsonString(processStatus));
    }

    /**
     * 利用正则表达式进行数传帧数据提取
     */
    @Test
    public void dataExtract() throws Exception {
        String[] fileNameList = new String[]{
                "03_QX0101_9982108_OP_DTZN_1_B20211030_084343_116_0001.dat",
        };

        for (String fileName : fileNameList) {
            // String fileName = "03_QX0101_9982108_OP_DTZN_1_B20211028_210517_116_0001.dat";
            String inputPath = "E:\\Download\\" + fileName;
            String outputPath = "E:\\Download\\" + fileName + "S";
            BufferedInputStream bis = new BufferedInputStream(new FileInputStream(inputPath));
            BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(outputPath));
            int len;
            byte[] bytes = new byte[4096];
            String leftFrame = "";
            int count = 0;
            while ((len = bis.read(bytes)) != -1) {
                String bin = leftFrame + HexUtil.bytesToBin(bytes);
                leftFrame = "";
                bin = bin.replaceAll("000110101100111111111100000111010100010011", ",000110101100111111111100000111010100010011");
                String[] splits = bin.split(",");
                for (String split : splits) {
                    if (!split.startsWith("000110101100111111111100000111010100010011")) {
                        /* 若不是数传帧直接跳过 */
                        continue;
                    }
                    int length = split.length();
                    if (length < 8192) {
                        /* 残缺帧 留给下一包 */
                        leftFrame = split;
                    } else {
                        /* 完整帧 截取多余部分 */
                        String frame = StrUtil.subWithLength(split, 0, 8192);
                        log.info("第{}帧", ++count);
                        bos.write(HexUtil.binToBytes(frame), 0, 1024);
                        bos.flush();
                        // log.info(HexUtil.bin2Hex(frame));
                    }
                }
            }
            bis.close();
            bos.close();
        }
    }
}
