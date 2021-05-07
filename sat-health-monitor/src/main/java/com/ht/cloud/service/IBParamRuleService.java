package com.ht.cloud.service;

import com.ht.cloud.bo.BParamRuleBO;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.entity.BParamRule;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BSatellite;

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
    void healthCheck(BParam bParam,BSatellite satellite, BParamData bParamData, BParamRule paramRule) throws ScriptException;

    List<BParamRuleBO> getRuleBySatelliteId(Long satelliteId);
}
