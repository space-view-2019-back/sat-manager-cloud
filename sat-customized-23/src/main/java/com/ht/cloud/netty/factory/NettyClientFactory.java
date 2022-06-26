package com.ht.cloud.netty.factory;

import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.utils.ServiceUtil;

import java.util.List;

/**
 * @program: sat_manager
 * @description: netty client简单工厂模式
 * @author: JiachengLai
 * @create: 2020-09-03
 **/

public class NettyClientFactory {

    public static void startTcpClient() {
        String isTestMode = ServiceUtil.serviceUtil.enumerateService.getByLabel("IsTestMode").getValue();

        List<BProviderTcp> tcpList = ServiceUtil.serviceUtil.providerTcpService.lambdaQuery()
                .eq(BProviderTcp::getType, 3)
                .eq(BProviderTcp::getIsServer, false)
                .eq(BProviderTcp::getIsDisable, false)
                .eq(BProviderTcp::getIsTest, "1".equals(isTestMode))
                .eq(BProviderTcp::getSatelliteId, 8L)
                .isNotNull(BProviderTcp::getSatelliteId)
                .list();

        tcpList.forEach(tcp -> {
            new BaseClient(tcp).connect();
        });
    }
}
