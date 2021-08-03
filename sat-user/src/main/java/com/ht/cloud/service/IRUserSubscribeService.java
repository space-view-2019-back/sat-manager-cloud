package com.ht.cloud.service;

import com.ht.cloud.entity.RUserSubscribe;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-29
 */
public interface IRUserSubscribeService extends IService<RUserSubscribe> {

    List<RUserSubscribe> queryUserSat(Long satelliteId);

    List<Long> querySatelliteIds(Long userId);

}
