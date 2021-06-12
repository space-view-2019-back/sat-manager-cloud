package com.ht.cloud.netty.client.receive;

import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.factory.netty.ReceiveFactory;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.BaseClientInitialize;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = false)
public class BaseReceiveClient extends BaseClient {

    public BaseReceiveClient(BProviderTcp providerTcp) {
        super(providerTcp);
        ReceiveFactory.putClient(providerTcp.getProviderId(),
   			 providerTcp.getSatelliteId(), this);
    }

    public void connect() {
        setHandler(new BaseClientInitialize(this));
        super.connect();
    }
}
