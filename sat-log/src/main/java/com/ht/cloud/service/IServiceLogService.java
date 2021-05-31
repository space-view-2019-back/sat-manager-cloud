package com.ht.cloud.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.SServiceLogBO;
import com.ht.cloud.entity.SServiceLog;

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


    List<SServiceLogBO> queryLogByCondition(Number type, Long typeInfo,LocalDateTime startTime, LocalDateTime endTime, Long satelliteId,Long userId);

    List<SServiceLog> keyMessages(Long satelliteId);
}
