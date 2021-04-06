package com.ht.cloud.controller;

import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.BTle;
import com.ht.cloud.response.Response;
import com.ht.cloud.service.IBTleService;
import com.ht.cloud.utils.ResponseUtil;
import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.pqc.crypto.sphincs.SPHINCSPublicKeyParameters;
import org.omg.CORBA.PUBLIC_MEMBER;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 卫星轨道相关Controller
 */
@Slf4j
@RestController
@RequestMapping("bTle")
@RefreshScope
public class BTleController {

    @Autowired
    IBTleService ibTleService;

    //获取最新的两行数
    @RequestMapping(value = "/getLatestTleBySatelliteId", method = {RequestMethod.GET, RequestMethod.POST})
    public Response getLatestTleBySatelliteId(@RequestBody BTle bTle) {
        Long satelliteId = bTle.getSatelliteId();
        BTle tle = ibTleService.getLatestTleBySatelliteId(satelliteId);
        return ResponseUtil.successResponse(tle);
    }

    //新增一条两行数,适用于操作人员手动新增数据
    @RequestMapping(value = "/insert", method = {RequestMethod.PUT,RequestMethod.POST})
    public Response insert(@RequestBody BTle bTle) {
        ibTleService.save(bTle);
        return ResponseUtil.successResponse("新增成功");
    }

    //删除一条两行数
    @RequestMapping(value = "/delete", method = {RequestMethod.DELETE})
    public Response delete(@RequestBody BTle bTle) {
        Long bTleId = bTle.getId();
        ibTleService.removeById(bTleId);
        return ResponseUtil.successResponse("删除id为" + bTleId + "的数据成功");
    }

    //根据id修改两行数
    @RequestMapping(value = "/update", method = {RequestMethod.POST})
    public Response update(@RequestBody BTle bTle) {
        ibTleService.updateById(bTle);
        return ResponseUtil.successResponse("更新" + bTle.getName() + "的信息成功");
    }

    //查询所有的两行数
    @RequestMapping(value = "/queryInfo",method = {RequestMethod.GET})
    public Response queryAll(){
        List<BTle> bTleList = ibTleService.lambdaQuery().orderByAsc(BTle::getId).list();
        return ResponseUtil.successResponse(bTleList);
    }

}
