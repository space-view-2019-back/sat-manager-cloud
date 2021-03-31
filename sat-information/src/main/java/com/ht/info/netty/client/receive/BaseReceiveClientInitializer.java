package com.ht.info.netty.client.receive;

import com.ht.cloud.entity.BSatellite;
import com.ht.info.netty.client.BaseClient;
import com.ht.info.netty.client.BaseClientInitialize;
import com.ht.info.netty.client.instruction.BaseInstructionClient;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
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
