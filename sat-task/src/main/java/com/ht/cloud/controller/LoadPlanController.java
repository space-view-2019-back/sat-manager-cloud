package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.LoadAttributeBo;
import com.ht.cloud.entity.BCaretakerPlanManaage;
import com.ht.cloud.entity.BLoadParamInfo;
import com.ht.cloud.entity.BLoadPlan;
import com.ht.cloud.enums.*;
import com.ht.cloud.service.IBCaretakerPlanManaageService;
import com.ht.cloud.service.IBLoadParamInfoService;
import com.ht.cloud.service.IBLoadPlanService;
import com.ht.cloud.service.feign.SatAuthUserFeignService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.StpUtil;
import com.ht.cloud.vo.SLoadPlanVo;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;


@RestController
@RequestMapping("/loadPlan")
public class LoadPlanController {
    @Autowired
    private SatAuthUserFeignService satAuthUserFeignService;

    @Autowired
    private IBLoadPlanService loadPlanService;

    @Autowired
    private IBLoadParamInfoService loadParamInfoService;

    @Autowired
    private IBCaretakerPlanManaageService caretakerPlanManaageService;

    /**
     * 任务计划开始或更新
     *
     * @return
     */
    @RequestMapping(value = "/startPlan", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Object> startPlan(HttpServletRequest request, @RequestBody BLoadPlan data) {
        //参数合格校验
        if (ObjectUtils.isEmpty(data.getId())
                || null == EnableStatusEnum.getEnumByType(data.getDataAchieve())
                || null == EnableStatusEnum.getEnumByType(data.getDataUsable())) {
            return CommonResponse.validateError("id,dataUsable,dataAchieve不能为空！");
        }

        List<LoadAttributeBo> attributeList = new ArrayList<>();
        //任务需求参数列表校验
        for (LoadAttributeBo vo : data.getAttributeList()) {
            LoadTaskAttributeEnum checkEnum = LoadTaskAttributeEnum.checkAttribute(vo.getCode(), TaskTypeEnum.REMOTE_SENSING_TASK.getType());
            if (StringUtils.isEmpty(vo.getValue())
                    || null == checkEnum) {
                return CommonResponse.validateError(JacksonUtil.toJsonString(vo) + "不能为空!");
            }
            //描述没有校验，避免描述错误
            vo.setDesc(checkEnum.getDesc());
            attributeList.add(vo);
        }

        BLoadPlan etyInfo = loadPlanService.lambdaQuery().eq(BLoadPlan::getId, data.getId()).one();
        etyInfo.setStatus(LoadPlanStatusEnum.HANDLE.getCode());
        //####更新人获取
        etyInfo.setUpdateBy(satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId());
        etyInfo.setUpdateTime(LocalDateTime.now());
        etyInfo.setActualStartTime(LocalDateTime.now());
        etyInfo.setDataAchieve(data.getDataAchieve());
        etyInfo.setDataUsable(data.getDataUsable());
        etyInfo.setDescription(data.getDescription());
        loadPlanService.saveOrUpdate(etyInfo);

        //需求参数可能更改，删除重新插入
        loadParamInfoService.lambdaUpdate().eq(BLoadParamInfo::getLoadTaskId, data.getId())
                .eq(BLoadParamInfo::getPlanType, data.getPlanType())
                .eq(BLoadParamInfo::getFunctionType, FunctionTypeEnum.TASK.getCode()).remove();

        List<BLoadParamInfo> paramList = new ArrayList<>();
        attributeList.forEach(attribute -> {
            BLoadParamInfo ety = new BLoadParamInfo();
            ety.setLoadTaskId(data.getId());
            ety.setParamDesc(attribute.getDesc());
            ety.setParamValue(attribute.getValue());
            ety.setParamKey(attribute.getCode());
            ety.setPlanType(etyInfo.getPlanType());
            ety.setFunctionType(FunctionTypeEnum.PLAN.getCode());
            paramList.add(ety);
        });
        loadParamInfoService.saveBatch(paramList);

        return CommonResponse.success();
    }

    /**
     * 任务计划结束
     *
     * @param data SLoadPlan
     * @return
     */
    @RequestMapping(value = "/endPlan", method = {RequestMethod.POST, RequestMethod.GET})
    public CommonResponse<Object> confirm(HttpServletRequest request, @RequestBody SLoadPlanVo data) {
        //参数合格校验
        if (ObjectUtils.isEmpty(data.getId())
                || !LoadPlanStatusEnum.COMPLETE.getCode().equals(data.getStatus())) {
            return CommonResponse.validateError("id不能为空！");
        }

        //避免需求重复确认
        BLoadPlan etyInfo = loadPlanService.lambdaQuery().eq(BLoadPlan::getId, data.getId()).one();
        if (LoadPlanStatusEnum.COMPLETE.getCode().equals(data.getStatus())) {
            return CommonResponse.validateError("该数据已不能修改");
        }

        etyInfo.setActualEndTime(LocalDateTime.now());
        etyInfo.setUpdateTime(LocalDateTime.now());
        //####更新人获取
        etyInfo.setUpdateBy(satAuthUserFeignService.getUserInfo(StpUtil.getToken(request)).getId());
        etyInfo.setStatus(data.getStatus());
        loadPlanService.saveOrUpdate(etyInfo);

        if (!StringUtils.isEmpty(data.getDescription())) {
            etyInfo.setDescription(data.getDescription());
        }

        BCaretakerPlanManaage planInfo = caretakerPlanManaageService.lambdaQuery().eq(BCaretakerPlanManaage::getId, etyInfo.getTaskId()).one();
        //流程结束
        String msg = "方案执行完成，详情请查看...";
        caretakerPlanManaageService.endPlan(planInfo, msg);
        return CommonResponse.success();
    }
}
