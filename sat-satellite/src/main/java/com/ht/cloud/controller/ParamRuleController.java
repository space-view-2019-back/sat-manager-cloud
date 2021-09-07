package com.ht.cloud.controller;


import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import java.util.*;

@Slf4j
@RestController
@RequestMapping("paramRule")
public class ParamRuleController {
    @Autowired
    private IBParamRuleService paramRuleService;
    @Autowired
    private IBParamService paramService;
    @Autowired
    private IRedisService redisService;
    @Autowired
    private IBProviderService providerService;

    /**
     * 新增或修改参数判读规则
     *
     * @param paramRule
     * @return
     */
    @RequestMapping("saveOrUpdateParamRule")
    public CommonResponse saveOrUpdateParamRule(@RequestParam String paramRule) {
        BParamRule bParamRule = JacksonUtil.parseObject(paramRule, BParamRule.class);
        Map<Long, Long> satMap = new HashMap<>();
        satMap.put(bParamRule.getSatelliteId(), bParamRule.getSatelliteId());
        CommonResponse<String> result = validateSatelliteStatus(satMap);
        if (!result.isStatus()) {
            return result;
        }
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
        ServiceUtil.serviceUtil.resetParamRuleEtyCache();
        ServiceUtil.serviceUtil.resetParamRulesCache();
        return CommonResponse.success("");
    }

    /**
     * 查询所有参数判读规则
     */
    @RequestMapping("queryAllRule")
    public CommonResponse<IPage<BParamRule>> queryAllRule(Long size, Long current, Long satelliteId, HttpServletRequest request) {
        Page<BParamRule> page = new Page<>();
        page.setCurrent(current);
        page.setSize(size);
        IPage<BParamRule> paramRuleIPage = paramRuleService.queryParamRulePaging(page, satelliteId);
        return CommonResponse.success(paramRuleIPage);
    }

    /**
     * 删除判读规则
     */
    @RequestMapping("/deleteParamRule")
    public CommonResponse<String> deleteParamRule(Long[] ids) {
        List<BParamRule> paramRules = paramRuleService.lambdaQuery().in(BParamRule::getId, ids).list();
        Map<Long, Long> satMap = new HashMap<>();
        for (BParamRule paramRule : paramRules) {
            satMap.put(paramRule.getSatelliteId(), paramRule.getSatelliteId());
        }
        CommonResponse<String> result = validateSatelliteStatus(satMap);
        if (!result.isStatus()) {
            return result;
        }
        for (Long id : ids) {
            paramRuleService.lambdaUpdate().eq(BParamRule::getId, id).remove();
        }
        //刷新参数判读规则缓存
        ServiceUtil.serviceUtil.resetParamRuleEtyCache();
        ServiceUtil.serviceUtil.resetParamRulesCache();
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

    /**
     * @param satMap
     * @return
     */
    private CommonResponse<String> validateSatelliteStatus(Map<Long, Long> satMap) {
        List<BProvider> providerList =
                providerService.lambdaQuery().select(BProvider::getId).eq(BProvider::getIsDisable, false).list();
        /*检查供应商下的卫星是否过境*/
        if (CollectionUtil.isNotEmpty(providerList)) {
            for (BProvider bProvider : providerList) {
                for (Long satId : satMap.keySet()) {
                    String telemetryKey =
                            String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_PROVIDER_SATELLITE_ID_TELEMETRY_PLAN,
                                    bProvider.getId(), satId);
                    Object objData = redisService.get(telemetryKey);
                    if (null != objData) {
                        Object satObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, satId.toString());
                        if (null != satObj) {
                            BSatellite sat = JacksonUtil.parseObject(satObj.toString(), BSatellite.class);
                            return CommonResponse.error(sat.getCnName() + " 正在过境，请稍后修改");
                        }
                        return CommonResponse.error("卫星正在过境，请稍后修改");
                    }
                }
            }
        }
        return CommonResponse.success();
    }

    /**
     * 查询某个参数对应的判读规则
     *
     * @param paramId 参数ID
     * @return paramRuleList  返回参数对应的判读规则list
     */
    @RequestMapping("/queryRuleByParamId")
    public CommonResponse<List<BParamRule>> queryRuleByParamId(Long paramId) {
        List<BParamRule> paramRuleList = paramRuleService.lambdaQuery().eq(BParamRule::getParamId, paramId).list();
        return CommonResponse.success(paramRuleList);
    }

    /**
     * 刷新参数判读规则缓存
     */
    @RequestMapping("/resetParamRuleCache")
    public CommonResponse resetParamRuleCache() {
        //刷新参数判读规则缓存
        ServiceUtil.serviceUtil.resetParamRuleEtyCache();
        ServiceUtil.serviceUtil.resetParamRulesCache();
        return CommonResponse.success();
    }
}
