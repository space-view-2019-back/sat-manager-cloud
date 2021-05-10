package com.ht.cloud.service;

import com.ht.cloud.bo.BParamRuleBO;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.vo.HealthCheckResult;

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
    HealthCheckResult healthCheck(BSatellite satellite, BParam bParam, BParamData bParamData, List<BParamRule> paramRules);

    List<BParamRuleBO> getRuleBySatelliteId(Long satelliteId);
}
