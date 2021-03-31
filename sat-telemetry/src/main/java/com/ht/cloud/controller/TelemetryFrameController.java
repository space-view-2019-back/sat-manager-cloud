package com.ht.cloud.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * @program: sat-manager-cloud
 * @description: 遥测帧相关Controller
 * @author: JiachengLai
 * @create: 2021-03-16
 **/

@RestController
@RequestMapping("/telemetryFrame")
public class TelemetryFrameController {



    /**
     * 解析遥测帧
     *
     * @param frame 遥测帧
     */
    @PostMapping("/decode")
    public void decode(@RequestParam String frame) {

    }
}
