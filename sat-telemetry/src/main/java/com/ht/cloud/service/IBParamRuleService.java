package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.BParam;
import com.ht.cloud.model.entity.BParamData;
import com.ht.cloud.model.entity.BParamRule;
import com.ht.cloud.model.vo.HealthCheckResult;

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
    HealthCheckResult healthCheck(Boolean isAssociated, Long satelliteId, BParam bParam, BParamData bParamData, List<BParamRule> paramRules);
}
