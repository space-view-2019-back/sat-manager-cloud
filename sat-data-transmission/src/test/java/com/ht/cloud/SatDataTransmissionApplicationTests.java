package com.ht.cloud;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import com.ht.cloud.controller.DataTransmissionController;
import com.ht.cloud.dataHandler.DataTransmissionHandler;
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
import java.util.*;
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
        String source = "D:\\MV04_02300301_SC_20220720_002302_00000_0001.dat";
        String output = "E:\\Download\\output\\";
        dataTransmissionController.handleDataTransmissionFile(13L, null, source, output);
    }

    @Test
    public void testExtractHN2AncillaryData() {
        String canFilePath = "E:\\Download\\CAN数据.dat";
        List<String> ancillaryDataList = DataTransmissionHandler.extractHN2AncillaryData(new File(canFilePath));
        /* 解析辅助数据 */
        ancillaryDataList.forEach(ancillaryData -> {
            Map<String, Object> paramMap = new HashMap<>();
            paramMap.put("satelliteId", 13L);
            paramMap.put("packageName", "星敏广播包");
            paramMap.put("packageData", ancillaryData);
            paramMap.put("planId", 1L);
            HttpUtil.requestByGateway(HttpUtil.RequestType.POST_FORM,
                    String.format("%s/sat-telemetry/paramData/handleCustomizedPackage", "http://127.0.0.1:7000"),
                    JacksonUtil.toJsonString(paramMap),
                    null);
        });
    }

    @Test
    public void handlerDirectory() {
        Map<String,Integer> satIdMap = new HashMap<>();
        satIdMap.put("TM0101",18);
        String path = "E:\\test_data\\20230609";
        Arrays.stream(com.ht.cloud.utils.FileUtil.ls(path)).forEach(file -> {
            if(file.isFile()){
                Integer satelliteId = satIdMap.get(file.getName().split("_")[0]);
                try {
                    new DataTransmissionHandler(satelliteId.longValue(), IdUtil.getSnowflakeNextId(), file.getPath(),
                            file.getPath().replaceAll("\\.dat", cn.hutool.core.util.StrUtil.EMPTY)+File.separator).handleFile();

                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
        });

    }
}
