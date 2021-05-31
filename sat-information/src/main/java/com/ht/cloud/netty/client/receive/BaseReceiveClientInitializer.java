package com.ht.cloud.netty.client.receive;

import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.BaseClientInitialize;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
public class BaseReceiveClientInitializer extends BaseClient {

    public BaseReceiveClientInitializer(BProviderTcp providerTcp) {
        super(providerTcp);
    }

    public void connect() {
        setHandler(new BaseClientInitialize(this));
        super.connect();
    }
}
