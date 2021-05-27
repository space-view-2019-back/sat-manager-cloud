package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.RUserSubscribeBO;
import com.ht.cloud.entity.RUserSubscribe;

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

    List<RUserSubscribeBO> queryUnReadMessage(Long userId);
}
