package com.ht.cloud.lifecycle;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.controller.CheckController;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.service.IBFileHistoryService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.util.PythonHttpUtil;
import com.ht.cloud.util.ServiceUtil;
import com.ht.cloud.utils.FileUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.File;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;


@Component
@Slf4j
public class RunAtStart implements ApplicationRunner {

    @Autowired
    private IDEnumerateService enumerateService;

    @Autowired
    private IBFileHistoryService fileHistoryService;

    @Autowired
    private CheckController checkController;

    @Override
    public void run(ApplicationArguments args) {
        log.info(JacksonUtil.toJsonString(checkController.opencv()));
        log.info(JacksonUtil.toJsonString(checkController.gdal()));
        initPythonInfo();
        initRadiometricFile();
    }

    private void initPythonInfo() {
        DEnumerate pythonApiEnum = enumerateService.lambdaQuery().eq(DEnumerate::getLabel, "PythonApiUrl").one();
        if (ObjectUtil.isNotEmpty(pythonApiEnum)) {
            PythonHttpUtil.initReqUrl(pythonApiEnum.getValue());
        }
    }

    private void initRadiometricFile() {
        URL resourceUrl = this.getClass().getResource("/radiometric");
        File radFolderFile = new File(resourceUrl.getFile());
        for (File satFile : radFolderFile.listFiles()) {
            for (File radFile : satFile.listFiles()) {
                log.info("加载辐射坐标 {} # {}", satFile.getName(), radFile.getName());
                List<String> dataList = FileUtil.readLines(radFile, StandardCharsets.UTF_8);
                String gainKey = String.format("%s_%s_%s", satFile.getName(), radFile.getName(), "Gain"),
                        offsetKey = String.format("%s_%s_%s", satFile.getName(), radFile.getName(), "Offset");
                List<Double> gainList = new ArrayList<>(),
                        offsetList = new ArrayList<>();
                for (int dataIndex = 1; dataIndex < dataList.size(); dataIndex++) {
                    String[] dataArray = dataList.get(dataIndex).split("   ");
                    if (dataArray.length == 3) {
                        gainList.add(new Double(dataArray[0].trim()));
                        offsetList.add(new Double(dataArray[1].trim()));
                    }
                }
                ServiceUtil.getRadiometricDataMap().put(gainKey, gainList.stream().mapToDouble(Double::doubleValue).toArray());
                ServiceUtil.getRadiometricDataMap().put(offsetKey, offsetList.stream().mapToDouble(Double::doubleValue).toArray());
            }
        }
    }

//    /**
//     * FTP 扫描下载文件
//     */
//    @Scheduled(cron = "0/30 * * * * ?")
//    public void scanFtpFile() {
//        fileHistoryService.scanFtpFile();
//    }

}
