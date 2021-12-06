package com.ht.cloud.netty.client.instruction;

import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.netty.client.BaseClient;

/**
 * @program: SatManager
 * @description:
 * @author: JiachengLai
 * @create: 2020-01-14
 **/
public class BaseInstructionClient extends BaseClient {

    public BaseInstructionClient(BProviderTcp providerTcp) {
        super(providerTcp);
    }
    
}
