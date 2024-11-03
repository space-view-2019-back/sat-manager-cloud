package com.ht.cloud.controller;

import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.http.Method;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.ais.AisExtractConfig;
import com.ht.cloud.model.bo.ais.AisHandleInfo;
import com.ht.cloud.model.dto.PushObsAisDto;
import com.ht.cloud.model.enums.AisSourceEnum;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.thread.AisDataHandleThread;
import com.ht.cloud.utils.*;
import com.obs.services.model.ObsObject;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;

/**
 * 处理 AIS 数据相关的请求，包括数据推送和测试数据初始化等操作。
 */
@Slf4j
@RestController
@RequestMapping("/aisData")
public class AisDataController {

    @Autowired
    public IBSatelliteService satelliteService;

    /**
     * 处理通过 OBS 推送的 AIS 数据。
     *
     * @param obsAisDto 包含 AIS 数据的 DTO 对象
     * @return 返回一个表示操作结果的通用响应对象
     */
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

    /**
     * 验证 TCP 连接的状态。
     *
     * @return 返回一个表示连接状态的通用响应对象
     */
    @GetMapping("/validTcp")
    public CommonResponse<?> validTcp() {
        return CommonResponse.success(!ServiceUtil.instance.getCxwNettyClient().isConnectInterrupted());
    }

    /**
     * 处理通过远程文件上传的 AIS 数据。
     *
     * @param file 上传的文件
     * @return 返回一个表示操作结果的通用响应对象
     */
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

    /**
     * 触发测试数据的推送，并验证 TCP 连接的状态。
     *
     * @return 返回一个表示操作结果的通用响应对象
     */
    @GetMapping("/pushTestData")
    public CommonResponse<?> pushTestData() {
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            initTestData();
        });
        return CommonResponse.success(!ServiceUtil.instance.getCxwNettyClient().isConnectInterrupted());
    }

    /**
     * 初始化测试数据并将其推送到指定的接口。
     */
    private void initTestData() {
        Date checkDate = DateUtil.toDate(LocalDateTimeUtil.parse("2024-08-28 14:53:11", DatePattern.NORM_DATETIME_PATTERN));
//        Date  checkDate = DateUtil.toDate(LocalDateTimeUtil.parse("2024-08-28 00:00:00", DatePattern.NORM_DATETIME_PATTERN));
        List<ObsObject> obsObjList = HWOBSUtil.listObjects("qxsj-plat-ais", "dfh-ais", true);
        obsObjList.stream().filter(obsObject -> obsObject.getMetadata().getLastModified().after(checkDate)).forEach(obsObject -> {

            PushObsAisDto pushObsAisDto = new PushObsAisDto(obsObject.getObjectKey(), AisSourceEnum.TM_DATA);
            Method reqMethod = Method.POST;
            StringBuffer sb = new StringBuffer("http://10.67.194.7:30576/sat-ais-monitor/aisData/pushByObs");
            HttpRequest httpRequest = SatHttpUtil.createRequest(reqMethod, sb.toString());
            httpRequest.setUrl(sb.toString());
            String body = JacksonUtil.toJsonString(pushObsAisDto);
            httpRequest.body(body, "application/json");
            log.info("json 内容 {} ", body);
            httpRequest.setConnectionTimeout(10000);
            Map<String, String> headers = new HashMap<>();
            headers.put("Authorization", "cATWuxPB3OhfdcVlIbQu5oQDpot4uqrm6hnBpbDTAkNNlX0f4FL6TG4ARP9RXTg5z0J1nSdFqidasVWJs8vwDXZHfZ4Dqyo4YuXczwmnFL0ftf3FWsM5vuMNNW9nHJf5");
            httpRequest.addHeaders(headers);
            log.info("接口UTL#{}", httpRequest.getUrl());
            HttpResponse response = httpRequest.execute();
            if (response.isOk()) {
                String ret = response.body();
                log.info("接口返回#{}", ret);
            }
//            aisDataController.pushByObs(pushObsAisDto);
        });
    }

}
