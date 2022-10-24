package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.enums.ProviderTcpTypeEnum;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2021-05-24
 */
public interface IBProviderTcpService extends IService<BProviderTcp> {

    List<BProviderTcp> queryProviderTcp(ProviderTcpTypeEnum type, Boolean isServer);
    
    BProviderTcp getProviderTcp(Long providerId, Long satelliteId, ProviderTcpTypeEnum type);

    List<BSatellite> getEqualsHostSatellite(BProviderTcp tcpInfo);

    BProviderTcp getSingleProviderTcp(BProviderTcp  queryInfo);
}
