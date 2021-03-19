package com.ht.info.config.redis;

import org.springframework.stereotype.Component;

@Component
public interface RedisMessage {
	
	/**
	 * 推送群发自定义消息
	 * @param message
	 */
	public void receiveMessage(String message);
	
	/**
	 * 推送群发遥测消息
	 * @param  objArray[0] ==> message
	 * @param  objArray[0] ==> userId 
	 */
	public void receiveNormalMessage(Object[] objArray);
	
	
	/**
	 * 推送遥测参数消息
	 * @param objArray[0] ==>packageCodeTypeBParamsMap
	 * @param objArray[1] ==> satellite
	 */
	public void receiveParamsToSatMessage(Object[] objArray);

}