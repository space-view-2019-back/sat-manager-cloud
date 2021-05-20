package com.ht.cloud.controller;


import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BInstructionTemplate;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.service.IBInstructionTemplateService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.vo.BInstructionTemplateVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/instructionTemplate")
public class InstructionTemplateController {
    @Autowired
    IBInstructionTemplateService instructionTemplateService;
    @Autowired
    IRedisService redisService;
    @Autowired
    IBSatelliteService satelliteService;

    /**
     * 新增指令模板
     *
     * @param instructionTemplate 指令模板内容
     * @param request
     * @return
     */
    @RequestMapping(value = "/saveInsTemplate")
    public CommonResponse saveInsTemplate(BInstructionTemplate instructionTemplate, HttpServletRequest request) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        instructionTemplate.setCreateUserId(userId);
        instructionTemplateService.save(instructionTemplate);
        return CommonResponse.success();
    }

    /**
     * 修改现有的指令模板
     *
     * @param instructionTemplate
     * @param request
     * @return
     */
    @RequestMapping(value = "/updateInsTemplate")
    public CommonResponse updateInsTemplate(BInstructionTemplate instructionTemplate, HttpServletRequest request) {
        Long userId = AuthUtil.getUserInfo(request).getId();
        instructionTemplate.setUpdateUserId(userId);
        instructionTemplate.setUpdateTime(LocalDateTime.now());
        instructionTemplateService.saveOrUpdate(instructionTemplate);
        return CommonResponse.success();
    }

    /**
     * 获取卫星对应的指令模板内容
     *
     * @return
     */
    @RequestMapping(value = "/queryInsTemplateBySatid")
    public CommonResponse<Map<String, List<BInstructionTemplateVo>>> queryInsTemplateBySatid(Long satelliteId) {
        /*获取指令模板信息*/
        List<BInstructionTemplate> templates = instructionTemplateService.lambdaQuery().eq(BInstructionTemplate::getSatelliteId, satelliteId).list();
        List<BInstructionTemplateVo> templateVos = new ArrayList<>();
        Map<String, List<BInstructionTemplateVo>> map = new HashMap<>();
        /*组装指令模板内容*/
        for (BInstructionTemplate bIns : templates) {
            Long createUserId = bIns.getCreateUserId();
            Long updateUserId = bIns.getUpdateUserId();
            BSatellite satellite = satelliteService.lambdaQuery().eq(BSatellite::getId, satelliteId).one();
            BInstructionTemplateVo templateVo = new BInstructionTemplateVo();
            if (null != updateUserId) {
                SUser user1 = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_USER_USER, String.valueOf(updateUserId)).toString(), SUser.class);
                templateVo.setUpdaterName(user1.getUsername());
            }
            SUser user = JacksonUtil.parseObject(redisService.hGet(RedisGlobalConstant.HASH_SMC_USER_USER, String.valueOf(createUserId)).toString(), SUser.class);
            templateVo.setCreaterName(user.getUsername());
            templateVo.setSatelliteCNName(satellite.getCnName());
            templateVo.setId(bIns.getId());
            templateVo.setName(bIns.getName());
            templateVo.setDescription(bIns.getDescription());
            templateVo.setCreateTime(bIns.getCreateTime());
            templateVo.setUpdateUserId(bIns.getUpdateUserId());
            templateVo.setUpdateTime(bIns.getUpdateTime());
            templateVo.setSatelliteId(bIns.getSatelliteId());
            templateVo.setType(bIns.getType());
            templateVos.add(templateVo);
        }
        /*组装map*/
        templateVos.stream().collect(Collectors.groupingBy(BInstructionTemplateVo::getSatelliteId))
                .forEach((satId, tempaltes) -> {
                    map.put(String.valueOf(satId), tempaltes);
                });
        return CommonResponse.success(map);
    }

    /**
     * 删除指令模板
     *
     * @param id
     * @return
     */
    @RequestMapping(value = "/deleteInsTemplate")
    public CommonResponse deleteInsTemplate(Long id) {
        instructionTemplateService.lambdaUpdate().eq(BInstructionTemplate::getId, id).remove();
        return CommonResponse.success();
    }
}
