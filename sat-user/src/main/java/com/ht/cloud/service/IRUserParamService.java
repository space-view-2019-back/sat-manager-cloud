package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.RUserParam;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
public interface IRUserParamService extends IService<RUserParam> {


    List<RUserParam> queryUserSat(Long satelliteId);

    List<Long> querySatelliteIds(Long userId);
}
