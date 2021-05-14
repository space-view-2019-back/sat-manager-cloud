package com.ht.cloud.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.netty.client.factory.InstructionFactory;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.service.IDEnumerateService;

@RestController
@RequestMapping("/tcpService")
public class TcpServiceController {

	@Autowired
	IDEnumerateService iDEnumerateService;

	/**
	 * 发送指令到地面站
	 * @return
	 */
	@RequestMapping(value = "/sendInstruction", method = RequestMethod.POST)
	public CommonResponse<Boolean> sendInstruction(@RequestBody InstructionDataMessage data) {
		//匹配对应的卫星指令发送服务
		BaseInstructionClient clientInfo = InstructionFactory.getInstance().get(data.getSatelliteId());
		// 匹配失败，
		if (null == clientInfo) {
			return CommonResponse.error("未找到相应的卫星指令发送服务...");
		}
		return clientInfo.sendInstructions(data) ? CommonResponse.success(): CommonResponse.error("指令发送失败！");
	}
	
	
	/**
	 * tcp 断线重连
	 * @return
	 */
	@RequestMapping(value = "/reconnectServer", method = RequestMethod.POST)
	public CommonResponse<Boolean> reconnectServer(@RequestParam("satelliteId") Long satelliteId) {
		//匹配对应的卫星指令发送服务
		BaseInstructionClient clientInfo = InstructionFactory.getInstance().get(satelliteId);
		// 匹配失败，
		if (null == clientInfo) {
			return CommonResponse.error("未找到相应的卫星指令发送服务...");
		}
		//断线重连
		clientInfo.reconnect();
		return CommonResponse.success();
	}
	
}
