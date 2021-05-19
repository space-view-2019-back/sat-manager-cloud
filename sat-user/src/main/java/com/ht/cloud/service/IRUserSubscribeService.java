package com.ht.cloud.service;

import com.ht.cloud.entity.RUserSubscribe;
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
public interface IRUserSubscribeService extends IService<RUserSubscribe> {

    List<RUserSubscribe> queryUnReadMessage(Long userId);
}
