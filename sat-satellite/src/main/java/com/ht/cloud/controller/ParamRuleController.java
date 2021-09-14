package com.ht.cloud.controller;


import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.ParamRuleMessageBO;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.RuleTypeEnum;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.service.*;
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
    @Autowired
    private IRUserSubscribeService subscribeService;
    @Autowired
    private RocketMQService rocketMQService;

    /**
     * 新增或修改参数判读规则
     *
     * @param paramRule
     * @return
     */
    @RequestMapping("saveOrUpdateParamRule")
    public CommonResponse saveOrUpdateParamRule(@RequestParam String paramRule) {
        BParamRule bParamRule = JacksonUtil.parseObject(paramRule, BParamRule.class);
        BParam param = paramService.lambdaQuery().eq(BParam::getId, bParamRule.getParamId()).one();
        Map<Long, Long> satMap = new HashMap<>();
        satMap.put(bParamRule.getSatelliteId(), bParamRule.getSatelliteId());
        CommonResponse<String> result = validateSatelliteStatus(satMap);
        if (!result.isStatus()) {
            return result;
        }
        if (null == bParamRule.getId()) {
            bParamRule.setStatus(true);
            paramRuleService.save(bParamRule);
            //通知用户新增判读规则
            ParamRuleMessageBO message = new ParamRuleMessageBO();
            message.setType(RuleTypeEnum.getEnum(bParamRule.getRuleType()).getDescription());
            if (null != param) {
                message.setParamName(param.getParaName());
            }
            message.setContent("新增判读规则");
            message.setCurrentRuleDesc(bParamRule.getRuleDesc());
            pushParamRuleMessage(bParamRule.getParamId(), JacksonUtil.toJsonString(message));
        } else {
            BParamRule dbParamRule = paramRuleService.lambdaQuery().eq(BParamRule::getId, bParamRule.getId()).one();
            paramRuleService.saveOrUpdate(bParamRule);
            //通知用户判读规则变更
            ParamRuleMessageBO message = new ParamRuleMessageBO();
            message.setContent("参数判读规则变更");
            message.setPreviousRuleDesc(dbParamRule.getRuleDesc());
            message.setCurrentRuleDesc(bParamRule.getRuleDesc());
            if (null != param) {
                message.setParamName(param.getParaName());
            }
            message.setType(RuleTypeEnum.getEnum(bParamRule.getRuleType()).getDescription());
            pushParamRuleMessage(bParamRule.getParamId(), JacksonUtil.toJsonString(message));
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
        //通知用户判读规则被删除
        for (BParamRule paramRule : paramRules) {
            BParam param = paramService.lambdaQuery().eq(BParam::getId, paramRule.getParamId()).one();
            ParamRuleMessageBO message = new ParamRuleMessageBO();
            if (null != param) {
                message.setParamName(param.getParaName());
            }
            message.setContent("删除参数判读规则");
            message.setType(RuleTypeEnum.getEnum(paramRule.getRuleType()).getDescription());
            message.setCurrentRuleDesc(paramRule.getRuleDesc());
            pushParamRuleMessage(paramRule.getParamId(), JacksonUtil.toJsonString(message));
        }
        return CommonResponse.success("");
    }


    /**
     * 根据条件查询参数判读规则
     */
    @RequestMapping("/queryParamRuleByCondition")
    public CommonResponse<Object> queryParamRuleByCondition(Long satelliteId,
                                                                 @RequestParam(value = "name", required = false) String name,
                                                                 @RequestParam(value = "code", required = false) String code,
                                                                 Long current,Long size) {
        String paramCode = "";
        if (null != code){
            paramCode = code.toUpperCase(Locale.ROOT);
        }
        List<BParam> params = paramService.lambdaQuery().eq(BParam::getSatelliteId, satelliteId)
                .like(null != name, BParam::getParaName, name)
                .like(null != code, BParam::getParaCode, paramCode).list();
        List<Long> paramIds = new ArrayList<>();
        for (BParam param : params) {
            paramIds.add(param.getId());
        }
        Page <BParamRule> paramRulePage = new Page<>();
        paramRulePage.setCurrent(current);
        paramRulePage.setSize(size);
        if (paramIds.size() > 0) {
            IPage<BParamRule> paramRules = paramRuleService.queryRulePaging(paramRulePage,satelliteId,paramIds);
            return CommonResponse.success(paramRules);
        }else {
            return CommonResponse.success("没有匹配参数");
        }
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

    /**
     * 根据id查询判读规则
     */
    @RequestMapping("/queryParamRuleByIds")
    public CommonResponse<List<BParamRule>> queryParamRuleByIds(Long[] ids) {
        List<BParamRule> paramRules = paramRuleService.lambdaQuery().in(BParamRule::getId, ids).list();
        return CommonResponse.success(paramRules);
    }

    /**
     * 推送参数规则变更信息
     */
    public void pushParamRuleMessage(Long paramId, String message) {
        //通知订阅了此参数判读规则的用户
        List<RUserSubscribe> userSubscribes = subscribeService.lambdaQuery().eq(RUserSubscribe::getParamId, paramId)
                .eq(RUserSubscribe::getIsParamRuleReminder, true).list();
        for (RUserSubscribe userSubscribe : userSubscribes) {
            //推送用户
            WebSocketMessage webSocketMessage = new WebSocketMessage(WebSocketPushEnum.PARAM_RULE, userSubscribe.getUserId().toString(), message);
            rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_WEBSOCKET_PUSH_MSG, JacksonUtil.toJsonString(webSocketMessage));
        }
    }
}
