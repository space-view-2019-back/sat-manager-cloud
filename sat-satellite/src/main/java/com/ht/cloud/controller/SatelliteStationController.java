package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.RStationDetailBO;
import com.ht.cloud.bo.SatelliteStationBo;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("satelliteStation")
@RefreshScope
public class SatelliteStationController {
    @Autowired
    private IBSatelliteStationService satelliteStationService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBStationService stationService;
    @Autowired
    private IRStationDetailService detailService;
    @Autowired
    private ISUserService userService;

    /**
     * 新增或修改卫星和地面站关联
     *
     * @param bSatelliteStation
     * @return
     */
    @ResponseBody
    @RequestMapping(value = "/saveOrUpdate", method = {RequestMethod.POST})
    public CommonResponse saveOrUpdate(@RequestBody BSatelliteStation bSatelliteStation, HttpServletRequest request) {
        //检查数据库中是否有对应的关联,无则新增,有则修改
        //如果库中无对应的satellite和stationId,则返回,如果有则新增;
        Long userId = AuthUtil.getUserInfo(request).getId();
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
        Long satelliteId = bSatelliteStation.getSatelliteId();
        Long stationId = bSatelliteStation.getStationId();
        //查询数据库中是否有对应的卫星和地面站,若无则返回错误信息,有则新增或修改
        BSatellite bSatellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).one();
        BStation station = stationService.lambdaQuery().eq(BStation::getId, stationId).one();
        if (bSatellite == null) {
            return CommonResponse.error("该卫星不存在");
        } else if (station == null) {
            return CommonResponse.error("该地面站不存在");
        }
        satelliteStationService.saveOrUpdate(bSatelliteStation);
        //记录日志
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.SATELLITE_SATTION_CONNECT, user.getUsername() + " 新增了卫星:" + bSatellite.getCnName() + " 和地面站:" + station.getName() + " 关联", satelliteId, satelliteId);
        ServiceUtil.serviceUtil.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_SATELLITE_MANAGE_MSG, JacksonUtil.toJsonString(log));
        return CommonResponse.success("卫星:" + bSatellite.getCnName() + "和地面站:" + station.getName() + "关联成功");
    }

    /**
     * 删除地面站和卫星的关联
     *
     * @param satelliteStation
     * @return
     */
    @RequestMapping(value = "/deleteSatelliteStation")
    public CommonResponse<String> deleteSatelliteStation(@RequestBody BSatelliteStation satelliteStation, HttpServletRequest request) {
        try {
            Long userId = AuthUtil.getUserInfo(request).getId();
            SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
            Long satelliteId = satelliteStation.getSatelliteId();
            Long stationId = satelliteStation.getStationId();
            //查询数据库中是否有对应的卫星和地面站,若无则返回错误信息,有则新增或修改
            BSatellite bSatellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).one();
            BStation station = stationService.lambdaQuery().eq(BStation::getId, stationId).one();
            satelliteStationService.lambdaUpdate().eq(BSatelliteStation::getId, satelliteStation.getId()).remove();
            //记录日志
            SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.SATELLITE_SATTION_DISCONNECT, user.getUsername() + "解除卫星:" + bSatellite.getCnName() + " 和地面站:" + station.getName() + " 的关联", satelliteId, satelliteId);
            ServiceUtil.serviceUtil.rocketMQTemplate.syncSend(RocketMQGlobalConstant.TOPIC_SATELLITE_MANAGE_MSG, JacksonUtil.toJsonString(log));
            return CommonResponse.success("卫星:" + bSatellite.getCnName() + " 和地面站:" + station.getName() + " 解除关联成功");
        } catch (Exception e) {
            e.printStackTrace();
            return CommonResponse.error("卫星和地面站关联删除失败");
        }
    }

    /**
     * 根据卫星id查询该卫星与地面站的列表
     * key satellite
     *
     * @param satelliteId
     * @return
     */
    @RequestMapping(value = "/querySatelliteStation")
    public CommonResponse<Object> querySatelliteStation(@RequestParam("satelliteId") Long satelliteId) {
        List<SatelliteStationBo> list = satelliteStationService.getInfoBySatId(satelliteId);
        Map<Long, List<SatelliteStationBo>> map = new HashMap<>();
        map.put(satelliteId, list);
        System.out.println(map);
        return CommonResponse.success(map);
    }

    /**
     * 根据卫星id 和地面站任务类型显示合适的地面站
     */
    @RequestMapping("/selectStationBySatIdAndFunction")
    public CommonResponse<List<RStationDetailBO>> selectStationBySatIdAndFunction(Long satelliteId, String function) {
        List<RStationDetailBO> detailList = detailService.selectStationBySatIdAndFunction(satelliteId, function);
        return CommonResponse.success(detailList);
    }
}
