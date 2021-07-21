package com.ht.cloud.controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.conditions.update.LambdaUpdateChainWrapper;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.RStationDetail;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IRStationDetailService;
import com.ht.cloud.utils.JacksonUtil;

@RestController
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
    public CommonResponse<List<BStation>> listStationsByCondition(@RequestParam String queryCondition ) {
        BStation station = JacksonUtil.parseObject(queryCondition, BStation.class);
        if(null == station) {
           station = new BStation();
        }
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
        return CommonResponse.success(stations);
    }

    /**
     * 新建或修改站点
     */
    @RequestMapping("/saveOrUpdateStation")
    public CommonResponse<Object> saveOrUpdateStation(@RequestParam String condition ) {
        BStation station = JacksonUtil.parseObject(condition, BStation.class);
        if(null == station) {
            return CommonResponse.error("地面站信息不能为空");
        }
        /* 若为新建站点，默认设置站点启用 */
        boolean isSave = false;
        if (station.getId() == null) {
            station.setStatus(true);
            isSave = true;
        }
        /* 保存站点信息 */
        stationService.save(station);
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
        return CommonResponse.success();
    }

    /**
     * 
     * @param ids           ID集合
     * @param status        状态
     * @param description   描述
     * @return
     */
    @RequestMapping("/changeStatus")
    public CommonResponse<Object> changeStatus(@RequestParam("ids") String ids,@RequestParam("status") boolean status,@RequestParam ("description")String description) {
        LambdaUpdateChainWrapper<BStation> update = stationService.lambdaUpdate().set(BStation::getStatus, status);
        if(!StringUtils.isEmpty(description)) {
        	update.set(BStation::getDescription, description);
        }
        update.in(BStation::getId,Stream.of(ids.split(",")).map(Long::valueOf).collect(Collectors.toList())).update();
        return CommonResponse.success();
    }

    /**
     * 删除站点
     */
    @RequestMapping("/removeStation")
    public CommonResponse<Object> removeStation(Long id) {
        /* 删除站点 */
        stationService.lambdaUpdate().eq(BStation::getId, id).remove();
        /* 删除站点详情 */
        stationDetailService.lambdaUpdate().eq(RStationDetail::getStationId, id).remove();
        return CommonResponse.success();
    }
    
    public static void main(String[] args) {
        
        BStation st = new BStation();
        RStationDetail stadtail = new RStationDetail();
        
        List<RStationDetail> stationDetails = new ArrayList<>();
        stationDetails.add(stadtail);
        
        st.setStationDetails(stationDetails);
        System.out.println(JacksonUtil.toJsonString(st));
    }

}
