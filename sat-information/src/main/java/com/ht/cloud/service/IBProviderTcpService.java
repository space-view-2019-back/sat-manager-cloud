package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BProviderTcp;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2021-05-24
 */
public interface IBProviderTcpService extends IService<BProviderTcp> {

    List<BProviderTcp> queryProviderTcp(Integer type, Boolean isTest, Boolean isServer);
    
    BProviderTcp getProviderTcp(Long providerId, Long satelliteId,Integer type,Boolean isTest);

}
