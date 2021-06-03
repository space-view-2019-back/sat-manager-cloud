package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("param")
@RefreshScope
public class ParamController {
    @Autowired
    private IBParamService ibParamService;
    @Autowired
    private ISUserService userService;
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
     * @param bParam 了          参数内容对象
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
     * 获取符合条件的用户拥有权限的参数
     */
    @ResponseBody
    @RequestMapping("/getRoleParamsByCondition")
    public CommonResponse getRoleParamsByCondition(@RequestParam("condition") String condition, HttpServletRequest request) {
        // 获取当前登录用户的参数权限
        Long userId = AuthUtil.getUserInfo(request).getId();
        SUser user = userService.lambdaQuery().eq(SUser::getId, userId).one();
        Set<Long> userParamIdSet = user.getParamIdSet();
        // 获取符合条件的数据
        BParam bParam = JacksonUtil.parseObject(condition, BParam.class);
        String paraCode = bParam.getParaCode();
        String paraName = bParam.getParaName();
        Long satelliteId = bParam.getSatelliteId();

        List<BParam> conditionParams = ibParamService.lambdaQuery()
                .likeRight(StrUtil.isNotBlank(paraCode), BParam::getParaCode, paraCode)
                .likeRight(StrUtil.isNotBlank(paraName), BParam::getParaName, paraName)
                .eq(satelliteId != null, BParam::getSatelliteId, satelliteId)
                .orderByAsc(BParam::getParaCode)
                .list();

        // 取交集
        conditionParams.removeIf(e -> !userParamIdSet.contains(e.getId()));
        return CommonResponse.success(conditionParams);
    }

    /**
     * 刷新用户订阅参数缓存
     */
    @RequestMapping("/initUserParamCache")
    public void initUserParamCache() {
        List<BParam> allParam = ibParamService.list();
        Map<String, String> idBParamMap = new HashMap<>();
        allParam.forEach(param -> {
            idBParamMap.put(String.valueOf(param.getId()), JacksonUtil.toJsonString(param));
        });
        redisService.hSetAll(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID, idBParamMap);
    }

    /**
     * 统计星座总异常数
     */
    @RequestMapping("/constellationExceptions")
    public CommonResponse<Integer> constellationExceptions(Long constellationId) {
        List<BSatellite> satellites = satelliteService.lambdaQuery().eq(BSatellite::getConstellationId, constellationId).list();
        Integer count = 0;
        for (BSatellite satellite : satellites) {
            Long satelliteId = satellite.getId();
            Integer exception = paramDataService.queryException(satelliteId);
            if (exception != 0) {
                count += exception;
            }
        }
        return CommonResponse.success(count);
    }
}
