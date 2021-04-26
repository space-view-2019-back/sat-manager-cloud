package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.utils.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("param")
@RefreshScope
public class ParamController {
    @Autowired
    private IBParamService ibParamService;

    /**
     * 查询卫星下所有的参数
     *
     * @param bParam
     * @return
     */
    @RequestMapping("selectBySatelliteId")
    public CommonResponse<List<BParam>> selectBySatelliteId(@RequestBody BParam bParam) {
        Long id = bParam.getSatelliteId();
        List<BParam> paramList = ibParamService.lambdaQuery().eq(BParam::getSatelliteId, id).list();
        return CommonResponse.success(paramList);
    }

    @RequestMapping("saveOrUpdate")
    public CommonResponse saveOrUpdate(@RequestBody BParam bParam) {
        String paramCode = bParam.getParaCode();
        ibParamService.saveOrUpdate(bParam);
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
    public CommonResponse getRoleParamsByCondition(@RequestParam("condition") String condition) {
        // 获取当前登录用户的参数权限
        SUser user = UserContext.getCurreentUser();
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
}
