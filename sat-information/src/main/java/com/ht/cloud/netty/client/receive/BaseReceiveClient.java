package com.ht.cloud.netty.client.receive;

import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.netty.client.BaseClient;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
public class BaseReceiveClient extends BaseClient {

    public BaseReceiveClient(BProviderTcp providerTcp) {
        super(providerTcp);
    }
}
