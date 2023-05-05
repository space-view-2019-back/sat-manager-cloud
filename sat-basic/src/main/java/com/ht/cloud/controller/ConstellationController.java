package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BConstellation;
import com.ht.cloud.service.IBConstellationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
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
     * 新增星座信息
     */
    @RequestMapping("/saveOrUpdateConstellation")
    public CommonResponse saveOrUpdateConstellation(@RequestBody BConstellation constellation) {
        constellationService.saveOrUpdate(constellation);
        return CommonResponse.success();
    }

    /**
     * 查询所有星座
     */
    @RequestMapping("/queryAllConstellation")
    public CommonResponse<List<BConstellation>> queryAllConstellation() {
        List<BConstellation> constellationList = constellationService.list();
        return CommonResponse.success(constellationList);
    }

}
