package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.dataHandler.FileDataTransmissionDataHandler;
import com.ht.cloud.entity.BDataTransmissionTask;
import com.ht.cloud.service.IBDataTransmissionTaskService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.time.LocalDateTime;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-20
 **/

@RestController
@Slf4j
@RequestMapping("/dataTransmission")
public class DataTransmissionController {
    @Autowired
    private IBDataTransmissionTaskService dataTransmissionTaskService;

    /**
     * 处理数传数据
     */
    @RequestMapping(value = "/handleDataTransmissionFile")
    public CommonResponse<Object> handleDataTransmissionFile(Long satelliteId, Long taskId, String sourceFilePath, String outputFolderPath) {
        /* 将datFile状态置为解析中 */
        this.dataTransmissionTaskService.lambdaUpdate()
                .eq(BDataTransmissionTask::getId, taskId)
                .set(BDataTransmissionTask::getDatFilePath, sourceFilePath)
                .set(BDataTransmissionTask::getDatFileParseFlag, 1)
                .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                .set(BDataTransmissionTask::getDatFileSize, new File(sourceFilePath).length())
                .update();

        FileDataTransmissionDataHandler dataHandler = new FileDataTransmissionDataHandler(satelliteId, taskId, sourceFilePath, outputFolderPath);
        /* 数传文件解析 */
        try {
            dataHandler.startHandle();
            /* 将datFile状态置为解析成功 */
            this.dataTransmissionTaskService.lambdaUpdate()
                    .eq(BDataTransmissionTask::getId, taskId)
                    .set(BDataTransmissionTask::getDatFileParseFlag, 2)
                    .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                    .update();
        } catch (Exception e) {
            e.printStackTrace();
            /* 将datFile状态置为解析失败 */
            this.dataTransmissionTaskService.lambdaUpdate()
                    .eq(BDataTransmissionTask::getId, taskId)
                    .set(BDataTransmissionTask::getDatFileParseFlag, 3)
                    .set(BDataTransmissionTask::getUpdateTime, LocalDateTime.now())
                    .update();
            return CommonResponse.error(e.getMessage());
        }
        return CommonResponse.success();
    }
}
