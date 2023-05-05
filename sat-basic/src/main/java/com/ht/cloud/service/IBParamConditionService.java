package com.ht.cloud.service;

import com.ht.cloud.entity.BParamCondition;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BParamReport;
import com.ht.cloud.entity.SUser;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2023-03-28
 */
public interface IBParamConditionService extends IService<BParamCondition> {

    List<BParamCondition> getParamConditionList(Long conditionId, SUser loginUser);

    List<BParamCondition> getParamConditionList(Long conditionId, Long satelliteId, SUser loginUser);
}
