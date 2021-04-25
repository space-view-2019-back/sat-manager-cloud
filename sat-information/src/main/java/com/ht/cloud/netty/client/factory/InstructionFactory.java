package com.ht.cloud.netty.client.factory;

import java.util.concurrent.ConcurrentHashMap;

import com.ht.cloud.netty.client.instruction.BaseInstructionClient;

public class InstructionFactory {

	public static ConcurrentHashMap<Long, BaseInstructionClient> getInstance() {
		return InstructionClient.INSTANCE.getInstance();
	}

	/**
	 * 枚举单例
	 * 
	 * @author WangHuan
	 * @date 2021年4月14日
	 */
	private enum InstructionClient {

		INSTANCE;

		private ConcurrentHashMap<Long, BaseInstructionClient> singleton;

		InstructionClient() {
			singleton = new ConcurrentHashMap<Long, BaseInstructionClient>();
		}

		private ConcurrentHashMap<Long, BaseInstructionClient> getInstance() {
			return singleton;
		}
	}
}
