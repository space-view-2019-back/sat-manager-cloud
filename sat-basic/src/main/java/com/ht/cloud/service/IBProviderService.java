package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.BProvider;

import java.util.List;
import java.util.Set;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2021-06-21
 */
public interface IBProviderService extends IService<BProvider> {

    List<BProvider> getAuthProvider(Set<Long> satelliteIdSet);
}
