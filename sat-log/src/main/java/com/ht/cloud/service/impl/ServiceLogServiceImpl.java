package com.ht.cloud.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.dao.mapper.ServiceLogMapper;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.service.IServiceLogService;
import com.ht.cloud.vo.QueryServiceLogVo;
import com.ht.cloud.vo.ServiceLogVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-19
 */
@Service
public class ServiceLogServiceImpl extends ServiceImpl<ServiceLogMapper, SServiceLog> implements IServiceLogService {

    @Autowired
    ServiceLogMapper serviceLogMapper;

    @Override
    public IPage<SServiceLog> listWithDetailPaging(Page<SServiceLog> pageInfo,
                                                   LambdaQueryWrapper<SServiceLog> queryWrapper) {
        // TODO Auto-generated method stub
        return serviceLogMapper.listWithDetailPaging(pageInfo, queryWrapper);
    }


    @Override
    public IPage<SServiceLogBO> queryLogByCondition(Page<SServiceLogBO> page, QueryServiceLogVo query) {
        return serviceLogMapper.queryLogByCondition(page, query);
    }

    @Override
    public JSONObject queryObject(String tableName, Long id) {
        JSONObject objects = serviceLogMapper.queryObject(tableName, id);
        return objects;
    }

    @Override
    public IPage<SServiceLog> queryPaging(Page<SServiceLog> page, ServiceLogVo query) {
        return serviceLogMapper.queryPaging(page, query);
    }
}
