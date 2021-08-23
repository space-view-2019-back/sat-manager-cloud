package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BParamData;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-28
 */
public interface IBParamDataService extends IService<BParamData> {

    List<BParamData> exueteQuery(LambdaQueryChainWrapper<BParamData> lambdaQuery);
    
    List<BParamData> exueteQuery(QueryWrapper<BParamData> query);
}
