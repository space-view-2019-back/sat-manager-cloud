package com.ht.cloud.service;

import com.ht.cloud.bo.BParamRuleBO;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.baomidou.mybatisplus.extension.service.IService;

import javax.script.ScriptException;
import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
public interface IBParamRuleService extends IService<BParamRule> {
    void startHealthCheck(BParamData bParamData);

    void healthCheck(BParamData bParamData, BParamRule paramRule) throws ScriptException;

    void setRules(BParamRule paramRule);

    List<BParamRuleBO> getRuleBySatelliteId(Long satelliteId);
}
