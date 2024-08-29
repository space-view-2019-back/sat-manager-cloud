package com.ht.cloud.controller;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.ais.AisExtractConfig;
import com.ht.cloud.model.bo.ais.AisHandleInfo;
import com.ht.cloud.model.dto.PushObsAisDto;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.thread.AisDataHandleThread;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutorService;

@Slf4j
@RestController
@RequestMapping("/aisData")
public class AisDataController {

    @Autowired
    public IBSatelliteService satelliteService;

    @PostMapping("/pushByObs")
    public CommonResponse<?> pushByObs(@RequestBody @Valid PushObsAisDto obsAisDto) {
        log.info("playbackByObs AIS数据  ####{}", JacksonUtil.toJsonString(obsAisDto));
        AisExtractConfig aisExtractConfig = satelliteService.getAisExtractConfig(obsAisDto.getPath());
        ExecutorService executorService = ServiceUtil.instance.getNewSingleThreadPoolMap().get(aisExtractConfig.getSatEnName());
        if (ObjectUtil.isNotNull(executorService)) {
            executorService.execute(new AisDataHandleThread(AisHandleInfo.makeObs(aisExtractConfig, obsAisDto.getPath(), obsAisDto.getSourceType())));
        }
        return CommonResponse.success();
    }

    @GetMapping("/validTcp")
    public CommonResponse<?> validTcp() {
        return CommonResponse.success(!ServiceUtil.instance.getCxwNettyClient().isConnectInterrupted());
    }

    @RequestMapping("/pushByRemoteFile")
    public CommonResponse<?> pushByRemoteFile(@RequestParam MultipartFile file) {
        AisExtractConfig aisExtractConfig = satelliteService.getAisExtractConfig(file.getOriginalFilename());
        File tempFile = new File(ServiceUtil.instance.getTempPath() + file.getOriginalFilename());
        try {
            file.transferTo(tempFile);
            log.info("AIS文件接收成功 =>>>>{}", tempFile.getPath());
        } catch (IOException e) {
            return CommonResponse.errorMsg("AIS文件接收失败: " + file.getOriginalFilename());
        }
        ExecutorService executorService = ServiceUtil.instance.getNewSingleThreadPoolMap().get(aisExtractConfig.getSatEnName());
        if (ObjectUtil.isNotNull(executorService)) {
            executorService.execute(new AisDataHandleThread(AisHandleInfo.makeLocal(aisExtractConfig, tempFile.getPath())));
        }
        return CommonResponse.success();
    }

}
