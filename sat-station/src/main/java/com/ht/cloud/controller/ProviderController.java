package com.ht.cloud.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.service.IBProviderService;

@RestController
@RequestMapping("/provider")
public class ProviderController {


    @Autowired
    private IBProviderService providerService;

    /**
     * 获取satellite
     */
    @RequestMapping("/list")
    public CommonResponse<List<BProvider>> listStationsByCondition() {
        return CommonResponse.success(providerService.lambdaQuery().list());
    }

}
