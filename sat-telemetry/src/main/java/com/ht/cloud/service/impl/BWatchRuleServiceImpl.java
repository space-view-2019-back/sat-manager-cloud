package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.googlecode.aviator.AviatorEvaluator;
import com.ht.cloud.cache.CacheManager;
import com.ht.cloud.dao.mapper.BWatchRuleMapper;
import com.ht.cloud.model.bo.HandleWatchRule;
import com.ht.cloud.model.bo.watch.ResetWatchRule;
import com.ht.cloud.model.entity.BParamData;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.BWatchRule;
import com.ht.cloud.model.vo.ParamHealthCheckResult;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IBWatchRuleService;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2023-11-20
 */
@Slf4j
@Service
public class BWatchRuleServiceImpl extends ServiceImpl<BWatchRuleMapper, BWatchRule> implements IBWatchRuleService {

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private BWatchRuleMapper watchRuleMapper;

    @Override
    public void initParamWatchRule() {
        initParamWatchRule(null);
    }

    @Override
    public void clearParamWatchRule() {
        CacheManager.clearWatchFormula();
        CacheManager.clearParamFormula();
        CacheManager.clearPreParamDataCache();
        CacheManager.clearCurrentParamData();
        CacheManager.clearParamErrorMessage();
        CacheManager.clearFormulaValidCount();
    }

    @Override
    public void initParamWatchRule(List<Long> dataIdList) {
        Map<Long, BSatellite> satelliteMap = satelliteService.lambdaQuery()
                .eq(BSatellite::getStatus, Boolean.TRUE).list()
                .stream().collect(Collectors.toMap(BSatellite::getId, sat -> sat));
        log.info("开始初始化参数规则,目前先做 【遥测参数判读规则】");
        AtomicInteger count = new AtomicInteger();
        List<BWatchRule> applyWatchRuleList = watchRuleMapper.loadWatchRule(dataIdList);
        applyWatchRuleList.stream().collect(Collectors.groupingBy(BWatchRule::getSatelliteId)).forEach((satId, watchRuleList) -> {
            BSatellite satellite = satelliteMap.get(satId);
            log.info("加载{}参数规则", satellite.getCnName());
            watchRuleList.forEach(watchRule -> {
                //表达式转换映射，并设置关联
                HandleWatchRule handleWatchRule = HandleWatchRule.transHandle(watchRule);
                List<Long> paramIdList = RegexUtil.getSnowflakeIds(watchRule.getFormula()).stream().map(item -> Long.valueOf(item)).collect(Collectors.toList());
                handleWatchRule.setJoinParamIdList(paramIdList);
                //与参数进行绑定
                paramIdList.forEach(paramId -> {
                    CacheManager.putParamFormula(paramId, handleWatchRule);
                    handleWatchRule.setCodeFormula(handleWatchRule.getCodeFormula().replaceAll(paramId.toString(), CacheManager.getBParam(paramId).getParaCode()));
                });
                /*表达式缓存，用于刷新缓存*/
                CacheManager.putWatchFormula(watchRule.getId(), watchRule.getFormula());
            });
            count.incrementAndGet();
        });
        log.info("参数规则初始化完成,共 {}", count.get());
    }

    @Override
    public void resetCache(ResetWatchRule resetWatchRule) {
        //清除旧的关联关系
        resetWatchRule.getRuleIds().forEach(ruleId -> {
            String oldFormula = CacheManager.getWatchFormula(ruleId);
            if (StrUtil.isNotBlank(oldFormula)) {
                List<Long> paramIdList = RegexUtil.getSnowflakeIds(oldFormula).stream().map(item -> Long.valueOf(item)).collect(Collectors.toList());
                paramIdList.forEach(paramId -> {
                    CacheManager.removeParamFormula(paramId, oldFormula);
                });
            }
        });
        //增加新增的规则
        initParamWatchRule(resetWatchRule.getRuleIds());
    }

    @Override
    public ParamHealthCheckResult healthCheck(Long satelliteId, BParamData paramData) {
        List<HandleWatchRule> watchRuleList = CacheManager.getParamFormula(paramData.getParamId());
        if (CollectionUtil.isEmpty(watchRuleList)) {
            return ParamHealthCheckResult.empty();
        }
        ParamHealthCheckResult result = new ParamHealthCheckResult(paramData.getParamId());
        watchRuleList.forEach(rule -> {
            Object executeObj = AviatorEvaluator.execute(rule.getFormula());
            log.info("【{}】预期执行结果 {} ,当前结果 {} ", rule.getRuleTitle(), rule.getFormulaResult(), executeObj);
            boolean executeResult = false;
            if (executeObj instanceof Boolean) {
                executeResult = (executeObj).equals(rule.getFormulaResult());
            }
            //与预期一致，触发配置信息
            if (executeResult) {
                Integer validCount = CacheManager.getFormulaValidCount(rule.getId());
                log.info("【{}】预期判读次数 {} ,当前判读次数 {} ", rule.getRuleTitle(), rule.getValidCount(), validCount);
                if (validCount.equals(rule.getValidCount())) {
                    log.error("=====错误触发===== ");
                    switch (rule.getType()) {
                        case TELEMETRY_PARAM -> {
                            result.addCheckDetail(rule);
                        }
                        default -> {
                            log.error("暂不支持 {} ", rule.getType().getDesc());
                        }
                    }
                    CacheManager.clearFormulaValidCount(rule.getId());
                }
            } else {
                CacheManager.clearFormulaValidCount(rule.getId());
            }
        });
        return result;
    }

}
