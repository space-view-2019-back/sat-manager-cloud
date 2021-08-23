package com.ht.cloud.service.impl;

import com.ht.cloud.entity.BParamData;
import com.ht.cloud.dao.mapper.BParamDataMapper;
import com.ht.cloud.service.IBParamDataService;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-28
 */
@Service
public class BParamDataServiceImpl extends ServiceImpl<BParamDataMapper, BParamData> implements IBParamDataService {

    @Override
    public List<BParamData> exueteQuery(LambdaQueryChainWrapper<BParamData> lambdaQuery) {
         return lambdaQuery.list();
    }

    @Override
    public List<BParamData> exueteQuery(QueryWrapper<BParamData> query) {
         return list(query);
    }

}
