package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BParam;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-23
 */
public interface IBParamService extends IService<BParam> {

    BParam getEntityByCache(Long satelliteId);
}
