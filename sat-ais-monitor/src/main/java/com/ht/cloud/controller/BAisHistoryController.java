package com.ht.cloud.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.ais.AisExtractResult;
import com.ht.cloud.model.dto.data.QueryAisHistoryDto;
import com.ht.cloud.model.entity.BAisHistory;
import com.ht.cloud.model.entity.RAisPushHistory;
import com.ht.cloud.model.enums.AisPushChannelEnum;
import com.ht.cloud.service.IBAisHistoryService;
import com.ht.cloud.service.IRAisPushHistoryService;
import com.ht.cloud.utils.CollectionUtil;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;


@RestController
@RequestMapping("/aisHistory")
public class BAisHistoryController {

    @Autowired
    private IBAisHistoryService aisHistoryService;


    @Autowired
    private IRAisPushHistoryService aisPushHistoryService;

    @PostMapping(value = "/listPage")
    public CommonResponse<Page<BAisHistory>> listPage(@RequestBody QueryAisHistoryDto queryDto) {
        if (CollectionUtil.isEmpty(queryDto.getSatelliteIds())) {
            queryDto.setSatelliteIds(null);
        }
        return CommonResponse.success(aisHistoryService.listPage(queryDto));
    }

    @PostMapping(value = "/aisParseDetail")
    public CommonResponse<AisExtractResult> aisParseDetail(@RequestParam(value = "historyId") Long historyId) {
        List<RAisPushHistory> aisPushHistoryList = aisPushHistoryService.lambdaQuery()
                .select(RAisPushHistory::getAisTotalInfo).eq(RAisPushHistory::getHistoryId, historyId).eq(RAisPushHistory::getPushChannel, AisPushChannelEnum.PUSH_DFH).list();
        return CommonResponse.success(JacksonUtil.parseObject(aisPushHistoryList.getFirst().getAisTotalInfo(), AisExtractResult.class));
    }

}
