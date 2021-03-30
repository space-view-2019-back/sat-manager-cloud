package com.ht.station.controller;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.response.Response;
import com.ht.cloud.utils.ResponseUtil;
import com.ht.station.entity.BStation;
import com.ht.station.entity.RStationDetail;
import com.ht.station.service.IBStationService;
import com.ht.station.service.IRStationDetailService;

import lombok.extern.slf4j.Slf4j;

@RestController
@Slf4j
@RequestMapping("/station")
public class StationController {

    @Autowired
    private IBStationService stationService;

    @Autowired
    private IRStationDetailService stationDetailService;

    /**
     * 获取satellite
     */
    @RequestMapping("/listStationsByCondition")
    public Response listStationsByCondition(@RequestBody BStation station) {
        Boolean status = station.getStatus();
        /* 获取地面站信息 */
        List<BStation> stations = stationService.lambdaQuery()
                .eq(status != null, BStation::getStatus, status)
                .orderByAsc(BStation::getId).list();
        /* 获取地面站频段和功能信息 */
        stations.forEach(item -> {
            List<RStationDetail> details = stationDetailService.lambdaQuery()
                    .eq(RStationDetail::getStationId, item.getId()).list();
            HashSet<String> frequencyChannels = new HashSet<>();
            HashSet<String> functions = new HashSet<>();
            details.forEach(detail -> {
                String frequencyChannel = detail.getFrequencyChannel();
                String function = detail.getFunction();
                frequencyChannels.addAll(Arrays.asList(frequencyChannel.split("\\|")));
                functions.addAll(Arrays.asList(function.split("\\|")));
            });
            item.setFrequencyChannels(frequencyChannels);
            item.setFunctions(functions);
            item.setStationDetails(details);
        });
        return ResponseUtil.successResponse(stations);
    }

    /**
     * 新建或修改站点
     */
    @RequestMapping("/saveOrUpdateStation")
    public Response saveOrUpdateStation(@RequestBody BStation station) {
        /* 若为新建站点，默认设置站点启用 */
        boolean isSave = false;
        if (station.getId() == null) {
            station.setStatus(true);
            isSave = true;
        }
        /* 保存站点信息 */
        stationService.saveOrUpdate(station);
        /* 保存站点详情信息 */
        List<RStationDetail> stationDetails = station.getStationDetails();
        // 如果是新建站点，将站点ID赋到站点详情中
        Long stationId = station.getId();
        if (isSave) {
            stationDetails.forEach(item -> {
                item.setStationId(stationId);
            });
        }
        stationDetailService.lambdaUpdate().eq(RStationDetail::getStationId, stationId).remove();
        stationDetailService.saveBatch(stationDetails);
        return ResponseUtil.successResponse();
    }

    /**
     * 禁用/启用站点
     */
    @RequestMapping("/toggleStationStatus")
    public Response toggleStationStatus(Long id) {
        BStation station = stationService.getById(id);
        Boolean status = station.getStatus();
        stationService.lambdaUpdate().set(BStation::getStatus, !status)
                .eq(BStation::getId, id).update();
        return ResponseUtil.successResponse();
    }

    /**
     * 删除站点
     */
    @RequestMapping("/removeStation")
    public Response removeStation(Long id) {
        /* 删除站点 */
        stationService.lambdaUpdate().eq(BStation::getId, id).remove();
        /* 删除站点详情 */
        stationDetailService.lambdaUpdate().eq(RStationDetail::getStationId, id).remove();
        return ResponseUtil.successResponse();
    }

	
}
