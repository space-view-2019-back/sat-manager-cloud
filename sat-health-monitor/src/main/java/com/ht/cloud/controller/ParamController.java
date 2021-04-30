package com.ht.cloud.controller;

import cn.hutool.core.collection.CollectionUtil;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.service.IBParamService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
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
     * @param satId 卫星ID
     * @return paramList    该卫星下所有的参数list
     */
    @RequestMapping("selectBySatelliteId")
    public CommonResponse<List<BParam>> selectBySatelliteId(Long satId) {
        List<BParam> paramList = ibParamService.lambdaQuery().eq(BParam::getSatelliteId, satId).list();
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
}
