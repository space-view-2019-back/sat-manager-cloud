package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.SUser;

import java.util.Set;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
public interface ISUserService extends IService<SUser> {

    Set<Long> queryHyPushParamSet();

    Set<Long> queryEfPushParamSet();
}
