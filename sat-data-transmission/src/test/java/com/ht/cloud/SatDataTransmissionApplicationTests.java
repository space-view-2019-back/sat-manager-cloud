package com.ht.cloud;

import cn.hutool.core.io.FileUtil;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;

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
