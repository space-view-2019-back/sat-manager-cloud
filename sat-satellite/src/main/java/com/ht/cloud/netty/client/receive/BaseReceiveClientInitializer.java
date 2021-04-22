package com.ht.cloud.netty.client.receive;

import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.BaseClientInitialize;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import lombok.Data;
import lombok.EqualsAndHashCode;


@EqualsAndHashCode(callSuper=false)
public class BaseReceiveClientInitializer extends BaseClient {
	
		private BaseInstructionClient instructionClient;
    
		public BaseReceiveClientInitializer(String host, int port,BSatellite satellite, String clientDesc) {
			super(host, port, satellite, clientDesc);
		}
		
		public void connect() {
			setHandler(new BaseClientInitialize(this,instructionClient));
			super.connect();
		}
}
