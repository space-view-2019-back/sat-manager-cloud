package com.ht.cloud.controller;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.ais.AisHandleInfo;
import com.ht.cloud.thread.AisDataParseThread;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 解析统计
 * </p>
 *
 * @author wh
 * @since 2024-08-08
 */
@Slf4j
@RestController
@RequestMapping("/aisHandle")
public class AisHandleController {

    @PostMapping("/parseAis")
    public CommonResponse<String> parseAis(@RequestBody @Valid AisHandleInfo aisHandleInfo) {
        log.info("parse AIS数据  ####{}", JacksonUtil.toJsonString(aisHandleInfo));
        ServiceUtil.instance.getNewSingleThreadPool().execute(new AisDataParseThread(aisHandleInfo));
        return CommonResponse.success();
    }

}
