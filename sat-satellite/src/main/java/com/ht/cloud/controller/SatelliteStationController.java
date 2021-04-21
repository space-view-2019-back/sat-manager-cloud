package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BSatelliteStation;
import com.ht.cloud.service.IBSatelliteStationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("satelliteStation")
@RefreshScope
public class SatelliteStationController {
    @Autowired
    private IBSatelliteStationService ibSatelliteStationService;

    //新增或修改卫星和地面站关联
    @ResponseBody
    @RequestMapping(value = "/saveOrUpdate", method = {RequestMethod.POST})
    public CommonResponse<String> saveOrUpdate(@RequestBody BSatelliteStation bSatelliteStation) {
        //检查数据库中是否有对应的关联,无则新增,有则修改
        //如果库中无对应的satellite和stationId,则返回,如果有则新增;
        Long satelliteId = bSatelliteStation.getSatelliteId();
        Long stationId = bSatelliteStation.getStationId();
        if (satelliteId != null && stationId != null) {
            ibSatelliteStationService.saveOrUpdate(bSatelliteStation);
            return CommonResponse.success("新增卫星和地面站关联成功");
        } else {
            return CommonResponse.error("参数错误");
        }
    }

    //删除地面站和卫星的关联
    @RequestMapping(value = "/deleteSatelliteStation", method = {RequestMethod.DELETE})
    public CommonResponse<String> deleteSatelliteStation(@RequestBody BSatelliteStation satelliteStation) {
        try {
            ibSatelliteStationService.lambdaUpdate().eq(BSatelliteStation::getId, satelliteStation.getId()).remove();
            return CommonResponse.success("卫星和地面站关联删除成功");
        } catch (Exception e) {
            e.printStackTrace();
            return CommonResponse.error("卫星和地面站关联删除失败");
        }
    }

    //卫星-地面站列表
    @RequestMapping(value = "/querySatelliteStation", method = {RequestMethod.POST})
    public CommonResponse<Object> querySatelliteStation(@RequestBody BSatelliteStation satelliteStation) {
        try {
            List<BSatelliteStation> satelliteAndStation = ibSatelliteStationService.lambdaQuery().orderByAsc(BSatelliteStation::getSatelliteId).list();
            return CommonResponse.success(satelliteAndStation);
        } catch (Exception e) {
            return CommonResponse.error("查询失败");
        }
    }
}
