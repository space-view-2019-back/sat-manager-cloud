package com.ht.cloud.service;

import com.ht.cloud.bo.RUserParamBO;
import com.ht.cloud.entity.RUserParam;
import com.baomidou.mybatisplus.extension.service.IService;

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

    List<RUserParamBO> querySubscribeInfo(Long userId,Long satelliteId);
}
