package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderFrameConfig;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2021-05-24
 */
public interface IBProviderFrameConfigService extends IService<BProviderFrameConfig> {

    List<BProviderFrameConfig> getConfig(BProvider provider);

}
