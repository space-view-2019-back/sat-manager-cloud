package com.ht.cloud.controller;

import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BSatelliteStation;
import com.ht.cloud.response.Response;
import com.ht.cloud.service.IBSatelliteStationService;
import com.ht.cloud.utils.ResponseUtil;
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
    public Response saveOrUpdate(@RequestBody BSatelliteStation bSatelliteStation) {
        //检查数据库中是否有对应的关联,无则新增,有则修改
        //如果库中无对应的satellite和stationId,则返回,如果有则新增;
        Long satelliteId = bSatelliteStation.getSatelliteId();
        Long stationId = bSatelliteStation.getStationId();
        if (satelliteId != null && stationId != null) {
            ibSatelliteStationService.saveOrUpdate(bSatelliteStation);
            return ResponseUtil.successResponse("新增卫星和地面站关联成功");
        } else {
            return ResponseUtil.errorResponse("参数错误");
        }
    }

    //删除地面站和卫星的关联
    @RequestMapping(value = "/deleteSatelliteStation", method = {RequestMethod.DELETE})
    public void deleteSatelliteStation(@RequestBody BSatelliteStation satelliteStation) {
        try {
            ibSatelliteStationService.lambdaUpdate().eq(BSatelliteStation::getId, satelliteStation.getId()).remove();
            log.info("删除成功");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    //卫星-地面站列表
    @RequestMapping(value = "/querySatelliteStation", method = {RequestMethod.POST})
    public Response querySatelliteStation(@RequestBody BSatelliteStation satelliteStation) {
        try {
            List<BSatelliteStation> satelliteAndStation = ibSatelliteStationService.lambdaQuery().orderByAsc(BSatelliteStation::getSatelliteId).list();
            return ResponseUtil.successResponse(satelliteAndStation);
        } catch (Exception e) {
            return ResponseUtil.errorResponse("查询失败");
        }
    }
}
