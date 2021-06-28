package com.ht.cloud.service;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.vo.QueryServiceLogVo;
import com.ht.cloud.vo.ServiceLogVo;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author WangHuan
 * @since 2021-04-19
 */
public interface IServiceLogService extends IService<SServiceLog> {

    IPage<SServiceLog> listWithDetailPaging(Page<SServiceLog> pageInfo, LambdaQueryWrapper<SServiceLog> queryWrapper);


    IPage<SServiceLogBO> queryLogByCondition(Page<SServiceLogBO> page, QueryServiceLogVo query);


    JSONObject queryObject(String tableName, Long id);

    IPage<SServiceLog> queryPaging(Page<SServiceLog> page, ServiceLogVo query);
}
