package com.ht.cloud.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBSatelliteService;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/provider")
public class ProviderController {
    
    @Autowired
    public IBSatelliteService satelliteService;
    
    /**
     * 3.2.5 遥控操作记录接口
     * 
     * @param satelliteCatlogNum 卫星两行根数代号
     * @param sendDate           发令日期，相对于2000年1月1日的积日，量化单位1天
     * @param sendTime           相应与当日零时的积秒，单位s
     * @param type               发令类型，0-数据 1-直接指令 2-间接指令
     * @param content            指令内容
     * @param status             执行结果，true-成功 false-失败
     * @return
     */
    @RequestMapping(value = "/instruction/list", method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Boolean> instructionList(@RequestParam String satelliteCatlogNum,@RequestParam Long sendDate,@RequestParam Long sendTime
        ,@RequestParam Integer type,@RequestParam String content ,@RequestParam Boolean status) {
        BSatellite sat = satelliteService.lambdaQuery().eq(BSatellite::getStationCatalogNumber, satelliteCatlogNum).one();
        if(null == sat) {
            return CommonResponse.error("satelliteCatlogNum 不存在");
        }
        log.info("instructionList #{} {} {} {} {} {}",satelliteCatlogNum,sendDate,sendTime,type,content,status);
        return CommonResponse.success();
    }
}
