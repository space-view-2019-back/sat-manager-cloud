package com.ht.cloud.controller;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.ServiceUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Slf4j
@RequestMapping("/tcpService")
public class TcpServiceController {
    @Autowired
    public RocketMQService rocketMQService;

    @Autowired
    public IBProviderService providerService;

    /**
     * 发送指令到地面站
     *
     * @param data 指令对象
     * @return 执行结果 CommonResponse
     */
    @RequestMapping(value = "/sendInstruction", method = RequestMethod.POST)
    public CommonResponse<Boolean> sendInstruction(@RequestBody InstructionDataMessage data) {
        // 匹配对应的卫星指令发送服务
        BaseInstructionClient clientInfo = InstructionFactory.getClient(data.getProviderId(), data.getSatelliteId());
        // 匹配失败，
        if (null == clientInfo) {
            return CommonResponse.error("未找到相应的卫星指令发送服务.ProviderId#" + data.getProviderId() + ".SatelliteId#{}." + data.getSatelliteId());
        }
        BSatellite satellite = ServiceUtil.util.satelliteService.getEntityBySatelliteId(data.getSatelliteId());
        return clientInfo.sendInstructions(data, satellite) ? CommonResponse.success()
                : CommonResponse.error("指令发送失败！");
    }

    /**
     * TCP 断线重连
     *
     * @return 执行结果 CommonResponse
     */
    @RequestMapping(value = "/reconnectServer", method = RequestMethod.POST)
    public CommonResponse<Boolean> reconnectServer(@RequestBody InstructionDataMessage data) {
        // 匹配对应的卫星指令发送服务
        BaseInstructionClient clientInfo = InstructionFactory.getClient(data.getProviderId(), data.getSatelliteId());
        // 匹配失败，
        if (null == clientInfo) {
            return CommonResponse.error("未找到相应的卫星指令发送服务.ProviderId#" + data.getProviderId() + ".SatelliteId#{}." + data.getSatelliteId());
        }
        // 断线重连
        clientInfo.reconnect();
        return CommonResponse.success();
    }
}
