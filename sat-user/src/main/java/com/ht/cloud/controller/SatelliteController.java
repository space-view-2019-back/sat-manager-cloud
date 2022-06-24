package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BConstellation;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBConstellationService;
import com.ht.cloud.service.IBSatelliteService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/satellite")
public class SatelliteController {

    @Autowired
    private IBConstellationService constellationService;

    @Autowired
    private IBSatelliteService satelliteService;

    /**
     * 查询卫星分组信息
     *
     * @return
     */
    @RequestMapping(value = "/querySatelliteGroup")
    public CommonResponse<Map<String, List<BSatellite>>> querySatelliteGroup() {
        Map<Long, String> constellationIdConstellationNameMap = constellationService.list()
                .stream()
                .collect(Collectors.toMap(BConstellation::getId, BConstellation::getConstellationName));
        List<BSatellite> satellites = satelliteService.lambdaQuery().select(BSatellite::getLabelName, BSatellite::getConstellationId, BSatellite::getCnName, BSatellite::getId).orderByAsc(BSatellite::getConstellationId).orderByAsc(BSatellite::getId).list();
        satellites.forEach(satellite -> {
            satellite.setConstellation(constellationIdConstellationNameMap.get(satellite.getConstellationId()));
        });
        Map<String, List<BSatellite>> constellationSatellitesMap = satellites.stream()
                .collect(Collectors.groupingBy(BSatellite::getConstellation));
        return CommonResponse.success(constellationSatellitesMap);
    }

}
