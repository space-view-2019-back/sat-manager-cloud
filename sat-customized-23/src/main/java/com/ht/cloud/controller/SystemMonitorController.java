package com.ht.cloud.controller;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.schedule.systemMonitor.SystemMonitor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @program: sat-manager-cloud
 * @description:
 * @author: JiachengLai
 * @create: 2021-07-20
 **/

@RestController
@Slf4j
@RequestMapping("/systemMonitor")
public class SystemMonitorController {

    /**
     * 分析系统监视数据文件
     */
    @RequestMapping(value = "/analysisSystemMonitorFile")
    public CommonResponse<Object> analysisSystemMonitorFile() {
        new SystemMonitor().getSystemStatus();
        return CommonResponse.success();
    }
}
