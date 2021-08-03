package com.ht.cloud.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParamRule;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBParamRuleService;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;

import cn.hutool.core.collection.CollectionUtil;
import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("paramRule")
@RefreshScope
public class ParamRuleController {
    @Autowired
    private IBParamRuleService paramRuleService;
    @Autowired
    private IRedisService redisService;
    @Autowired
    public IBProviderService providerService;
    /**
     * 自定义健康状态检查规则
     *
     * @param bParamRule 参数判读规则对象
     * @return CommonResponse  返回信息
     */
    @RequestMapping("/saveOrUpdateParamRule")
    public CommonResponse<String> saveOrUpdateParamRule(@RequestParam String condition) {
        BParamRule bParamRule  = JacksonUtil.parseObject(condition, BParamRule.class);
        //判断前端传来的paramId判断是否有对应的规则,不重复插入,无则插入新数据
        Long paramId = bParamRule.getParamId();
        if(null == bParamRule.getId()) {
            bParamRule.setStatus(true);
        }
        BParamRule dbParam = paramRuleService.lambdaQuery().eq(BParamRule::getParamId, paramId).one();
        if (null != dbParam && dbParam.getId().equals(bParamRule.getId())) {
            return CommonResponse.error("该参数已配置规则,请勿重复添加");
        }
        boolean isUpdateSuccess =  paramRuleService.saveOrUpdate(bParamRule);
        //刷新Redis缓存
        if (isUpdateSuccess) {
            /* 刷新相关参数规则缓存 */
            ServiceUtil.util.resetParamRuleEtyCache();
            ServiceUtil.util.resetParamRulesCache();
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
     * 根据规则ID删除判读规则
     *
     * @param id 规则ID
     * @return
     */
    @RequestMapping("/removeParamRule")
    public CommonResponse<String> removeParamRule(Long id) {
        BParamRule ety = paramRuleService.lambdaQuery().eq(BParamRule::getParamId, id).one();
        if(null == ety) {
            return CommonResponse.error("ID错误..");
        }
        Map<Long, Long> satMap = new HashMap<>();
        satMap.put(ety.getSatelliteId(), ety.getSatelliteId());
        CommonResponse<String> result =  validateSatelliteStatus(satMap);
        if(!result.isStatus()) {
            return result;
        }
        boolean isUpdateSuccess =  paramRuleService.lambdaUpdate().eq(BParamRule::getId, id).remove();
        //刷新Redis缓存
        if (isUpdateSuccess) {
            /* 刷新相关参数规则缓存 */
            ServiceUtil.util.resetParamRuleEtyCache();
            ServiceUtil.util.resetParamRulesCache();
        }
        return CommonResponse.success("删除成功");
    }

    
    /**
     * 修改参数规则状态
     */
    @RequestMapping(value = "/changeStatus")
    public CommonResponse<String> changeStatus(@RequestParam("ids") List<Long> ids,
        @RequestParam("isEnable") boolean isEnable) {
        List<BParamRule> insRulsList = paramRuleService.lambdaQuery().in(BParamRule::getId, ids)
            .eq(BParamRule::getStatus, !isEnable).list();
        if(CollectionUtil.isEmpty(insRulsList)) {
            return CommonResponse.success();
        }
        Map<Long, Long> ruleMap = new HashMap<>();
        Map<Long, Long> satMap = new HashMap<>();
        insRulsList.stream().forEach(item -> {
            ruleMap.put(item.getParamId(), item.getSatelliteId());
            satMap.put(item.getSatelliteId(), item.getSatelliteId());
        });
        CommonResponse<String> result =   validateSatelliteStatus(satMap);
        if(!result.isStatus()) {
            return result;
        }
        /* 数据更新 */
        boolean isUpdateSuccess = paramRuleService.lambdaUpdate().in(BParamRule::getId, ids)
            .eq(BParamRule::getStatus, !isEnable).set(BParamRule::getStatus, isEnable).update();
        if (isUpdateSuccess) {
            /* 刷新相关参数规则缓存 */
            ServiceUtil.util.resetParamRuleEtyCache();
            ServiceUtil.util.resetParamRulesCache();
        }
        return CommonResponse.success();
    }
    
    /**
     * 
     * @param satMap
     * @return
     */
    private CommonResponse<String> validateSatelliteStatus(Map<Long, Long> satMap){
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
                        if(null != satObj) {
                            BSatellite sat = JacksonUtil.parseObject(satObj.toString(), BSatellite.class);
                            return CommonResponse.error(sat.getCnName()+" 正在过境，请稍后修改");
                        }
                        return CommonResponse.error("卫星正在过境，请稍后修改");
                    }
                }
            }
        }
        
        return CommonResponse.success();
    }

}
