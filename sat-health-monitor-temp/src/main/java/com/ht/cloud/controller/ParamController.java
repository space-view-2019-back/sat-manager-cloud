package com.ht.cloud.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBParamDataService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;

import cn.hutool.core.collection.CollectionUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("param")
@RefreshScope
public class ParamController {
    @Autowired
    private IBParamService ibParamService;
    @Autowired
    private IRedisService redisService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBParamDataService paramDataService;

    /**
     * 查询卫星下所有的参数
     *
     * @param satId 卫星ID
     * @return paramList    该卫星下所有的参数list
     */
    @RequestMapping("selectBySatelliteId")
    public CommonResponse<List<BParam>> selectBySatelliteId(Long satId) {
        List<BParam> paramList = ibParamService.lambdaQuery().eq(BParam::getSatelliteId, satId).
                orderByAsc(BParam::getParaCode).list();
        return CommonResponse.success(paramList);
    }

    /**
     * 新增或修改参数内容
     *
     * @param bParam 参数内容对象
     * @return CommonResponse    返回信息
     */
    @RequestMapping("saveOrUpdate")
    public CommonResponse saveOrUpdate(@RequestBody BParam bParam) {
        ibParamService.saveOrUpdate(bParam);
        //刷新参数Redis缓存
        initUserParamCache();
        return CommonResponse.success("");
    }

    /**
     * 获取参数搜索项 key-'paraCode_paraName' value-'paraCode_paraName'
     */
    @ResponseBody
    @RequestMapping("/getParamSelectOptions")
    public CommonResponse getParamSelectOptions(BParam param) {
        /* 默认前端传进来的是paraCode，若无查询结果尝试匹配paraName */
        List<BParam> results = ibParamService.listParamByCondition(param);
        if (CollectionUtil.isEmpty(results)) {
            param.setParaName(param.getParaCode());
            param.setParaCode("");
            results = ibParamService.listParamByCondition(param);
        }
        StringBuilder builder = new StringBuilder();
        List<String> options = results.stream().map(item -> {
            builder.setLength(0);
            builder.append(item.getParaCode()).append("_").append(item.getParaName());
            return builder.toString();
        }).collect(Collectors.toList());
        return CommonResponse.success(options);
    }

    /**
     * 刷新参数缓存
     */
    @RequestMapping("/initUserParamCache")
    public void initUserParamCache() {
        List<BParam> allParam = ibParamService.list();
        Map<String, String> idBParamMap = new HashMap<>();
        allParam.forEach(param -> {
            idBParamMap.put(String.valueOf(param.getId()), JacksonUtil.toJsonString(param));
        });
        redisService.del(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID);
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, idBParamMap);
    }

//    /**
//     * 统计星座总异常数
//     */
//    @RequestMapping("/constellationExceptions")
//    public CommonResponse<Integer> constellationExceptions(Long constellationId) {
//        List<BSatellite> satellites = satelliteService.lambdaQuery().eq(BSatellite::getConstellationId, constellationId).list();
//        Integer count = 0;
//        for (BSatellite satellite : satellites) {
//            Long satelliteId = satellite.getId();
//            Integer exception = paramDataService.queryException(satelliteId);
//            if (exception != 0) {
//                count += exception;
//            }
//        }
//        return CommonResponse.success(count);
//    }
    
}
