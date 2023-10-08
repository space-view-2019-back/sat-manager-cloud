package com.ht.cloud.controller;

import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.entity.BConstellation;
import com.ht.cloud.service.IBConstellationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("constellation")
public class ConstellationController {
    @Autowired
    private IBConstellationService constellationService;
    /**
     * 查询所有星座
     */
    @RequestMapping("/queryAllConstellation")
    public CommonResponse<List<BConstellation>> queryAllConstellation() {
        List<BConstellation> constellationList = constellationService.list();
        return CommonResponse.success(constellationList);
    }

}
