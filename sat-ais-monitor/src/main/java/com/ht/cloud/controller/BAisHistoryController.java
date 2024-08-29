package com.ht.cloud.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.data.QueryAisHistoryDto;
import com.ht.cloud.model.entity.BAisHistory;
import com.ht.cloud.service.IBAisHistoryService;
import com.ht.cloud.utils.CollectionUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/aisHistory")
public class BAisHistoryController {

    @Autowired
    private IBAisHistoryService aisHistoryService;

    @PostMapping(value = "/listPage")
    public CommonResponse<Page<BAisHistory>> listPage(@RequestBody QueryAisHistoryDto queryDto) {
        if (CollectionUtil.isEmpty(queryDto.getSatelliteIds())) {
            queryDto.setSatelliteIds(null);
        }
        return CommonResponse.success(aisHistoryService.listPage(queryDto));
    }

}
