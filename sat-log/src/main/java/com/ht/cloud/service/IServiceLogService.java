package com.ht.cloud.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.vo.QueryServiceLogVo;

import java.time.LocalDateTime;
import java.util.List;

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


    List<SServiceLogBO> queryLogByCondition(Page<SServiceLogBO>page, QueryServiceLogVo query);


}
