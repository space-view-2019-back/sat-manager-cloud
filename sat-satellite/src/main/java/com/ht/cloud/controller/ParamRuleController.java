package com.ht.cloud.controller;


import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.CacheUtil;
import com.ht.cloud.utils.JacksonUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("paramRule")
public class ParamRuleController {
    @Autowired
    private IBParamRuleService paramRuleService;
    @Autowired
    private IBSatelliteService satelliteService;
    @Autowired
    private IBParamService paramService;
    @Autowired
    private IRedisService redisService;
    @Autowired
    private IRUserParamPermissionService paramPermissionService;

    /**
     * 新增或修改参数判读规则
     *
     * @param paramRule
     * @return
     */
    @RequestMapping("saveOrUpdateParamRule")
    public CommonResponse saveOrUpdateParamRule(@RequestParam String paramRule) {
        BParamRule bParamRule = JacksonUtil.parseObject(paramRule, BParamRule.class);
        if (null == bParamRule.getId()) {
            bParamRule.setStatus(true);
            paramRuleService.save(bParamRule);
        } else {
            Long id = bParamRule.getId();
            List<BParamRule> dbParamRule = paramRuleService.lambdaQuery().eq(BParamRule::getParamId, bParamRule.getParamId()).list();
            List<Long> ids = new ArrayList<>();
            for (BParamRule rule : dbParamRule) {
                ids.add(rule.getId());
            }
            if (dbParamRule.size() > 0 && ids.contains(id)) {
                paramRuleService.lambdaUpdate().eq(BParamRule::getId, id).update(bParamRule);
            }
        }
        //刷新参数判读规则缓存
        CacheUtil.initRuleIdRuleJsonsMap();
        CacheUtil.initParamIdRuleJsonsMap();
        return CommonResponse.success("");
    }

    /**
     * 查询所有参数判读规则
     */
    @RequestMapping("queryAllRule")
    public CommonResponse<IPage<BParamRule>> queryAllRule(Long size, Long current, Long satelliteId, HttpServletRequest request) {
//        /* 获取用户拥有的参数权限 */
//        Long userId = AuthUtil.getUserInfo(request).getId();
//        List<Long> paramIds = this.paramPermissionService.lambdaQuery()
//                .eq(RUserParamPermission::getUserId, userId)
//                .eq(satelliteId != null, RUserParamPermission::getSatelliteId, satelliteId)
//                .list().stream().map(RUserParamPermission::getParamId).collect(Collectors.toList());

        Page<BParamRule> page = new Page<>();
        page.setCurrent(current);
        page.setSize(size);
//        IPage<BParamRule> paramRuleIPage = paramRuleService.queryRulePaging(page,satelliteId,paramIds);
        IPage<BParamRule> paramRuleIPage = paramRuleService.queryParamRulePaging(page, satelliteId);
        return CommonResponse.success(paramRuleIPage);
    }

    /**
     * 删除判读规则
     */
    @RequestMapping("/deleteParamRule")
    public CommonResponse deleteParamRule(Long[] ids) {
        for (Long id : ids) {
            paramRuleService.lambdaUpdate().eq(BParamRule::getId, id).remove();
        }
        //刷新参数判读规则缓存
        CacheUtil.initRuleIdRuleJsonsMap();
        CacheUtil.initParamIdRuleJsonsMap();
        return CommonResponse.success("");
    }


    /**
     * 根据条件查询参数判读规则
     */
    @RequestMapping("/queryParamRuleByCondition")
    public CommonResponse<List<BParamRule>> queryParamRuleByCondition(Long satelliteId, String name) {
        List<BParamRule> paramRules = new ArrayList<>();
        List<BParam> params = paramService.lambdaQuery().eq(BParam::getSatelliteId, satelliteId).like(BParam::getParaName, name).last("limit 10 offset 0").list();
        for (BParam param : params) {
            List<BParamRule> bParamRules = paramRuleService.lambdaQuery().eq(BParamRule::getParamId, param.getId()).list();
            for (BParamRule bParamRule : bParamRules) {
                bParamRule.setParaCode(param.getParaCode());
                bParamRule.setParaName(param.getParaName());
                paramRules.add(bParamRule);
            }
        }
        //对list进行排序
        Collections.sort(paramRules, (o1, o2) -> {
            if (o2.getParaCode().compareTo(o1.getParaCode()) == 0) {
                return 1;
            }
            return o1.getParaCode().compareTo(o2.getParaCode());
        });
        return CommonResponse.success(paramRules);
    }

}
