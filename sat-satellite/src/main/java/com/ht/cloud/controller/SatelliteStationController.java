package com.ht.cloud.controller;

import com.ht.cloud.response.Response;
import com.ht.cloud.utils.ResponseUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("satelliteStation")
@RefreshScope
public class SatelliteStationController {
    //新增或新增卫星和地面站关联
    @ResponseBody
    @RequestMapping("/saveOrUpdate")
    public Response saveOrUpdate(){

        return ResponseUtil.successResponse("新增卫星和地面站关联成功");
    }
}
