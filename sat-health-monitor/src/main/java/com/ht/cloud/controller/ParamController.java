package com.ht.cloud.controller;

import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.response.Response;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.utils.ResponseUtil;
import lombok.extern.slf4j.Slf4j;
import org.omg.CORBA.PRIVATE_MEMBER;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("param")
@RefreshScope
public class ParamController {
    @Autowired
    private IBParamService ibParamService;
    @RequestMapping("selectById")
    public Response selectById(@RequestBody BParam bParam){
        Long id = bParam.getSatelliteId();
        List<BParam> paramList = ibParamService.selectById(id);
        return ResponseUtil.successResponse(paramList);

//        List<BParam> paramList = ibParamService.lambdaQuery().orderByAsc(BParam::getSatelliteId).list();
//        return ResponseUtil.successResponse(paramList);
    }
}
