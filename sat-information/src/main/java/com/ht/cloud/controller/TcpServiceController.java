package com.ht.cloud.controller;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.bo.WebSocketMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.WebSocketPushEnum;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.factory.provider.ProviderFactory;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.ThreadUtil;
import com.ht.cloud.websocket.push.InfoWebSocket;

import lombok.extern.slf4j.Slf4j;

@RestController
@Slf4j
@RequestMapping("/tcpService")
public class TcpServiceController {

    @Autowired
    private IRedisService redisService;

    /**
     * 发送指令到地面站
     * 
     * @param data
     *            指令对象
     * @return 执行结果 CommonResponse
     */
    @RequestMapping(value = "/sendInstruction", method = RequestMethod.POST)
    public CommonResponse<Boolean> sendInstruction(@RequestBody InstructionDataMessage data) {
        // 匹配对应的卫星指令发送服务
        String insRedKey =
            String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_INSTRUCTION_KEY, data.getSatelliteId());
        String instructionKey = String.valueOf(redisService.get(insRedKey));
        Object redisObj =
            redisService.hGet(RedisGlobalConstant.HASH_SMC_COMMON_BSATELLITE, String.valueOf(data.getSatelliteId()));
        BaseInstructionClient clientInfo = InstructionFactory.getClientInstance().get(instructionKey);
        // 匹配失败，
        if (null == clientInfo || null == redisObj) {
            return CommonResponse.error("未找到相应的卫星指令发送服务...");
        }
        BSatellite satellite = JacksonUtil.parseObject(redisObj.toString(), BSatellite.class);
        return clientInfo.sendInstructions(data, satellite) ? CommonResponse.success()
            : CommonResponse.error("指令发送失败！");
    }

    /**
     * TCP 断线重连
     * 
     * @param satelliteId
     *            卫星ID
     * @return 执行结果 CommonResponse
     */
    @RequestMapping(value = "/reconnectServer", method = RequestMethod.POST)
    public CommonResponse<Boolean> reconnectServer(@RequestParam("satelliteId") Long satelliteId) {
        // 匹配对应的卫星指令发送服务
        String insRedKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_INSTRUCTION_KEY, satelliteId);
        String instructionKey = String.valueOf(redisService.get(insRedKey));
        BaseInstructionClient clientInfo = InstructionFactory.getClientInstance().get(instructionKey);
        // 匹配失败，
        if (null == clientInfo) {
            return CommonResponse.error("未找到相应的卫星指令发送服务...");
        }
        // 断线重连
        clientInfo.reconnect();
        return CommonResponse.success();
    }

    /**
     * 使用本地文件进行遥测回放，测试用
     * 
     * @param satelliteId
     *            卫星ID
     * @return 没有意义的字符串
     */
    @RequestMapping(value = "/replayTelemetry", method = RequestMethod.POST)
    public String replayTelemetry(@RequestParam("satelliteId") Long satelliteId) {
        try {
            File file = new File("C:\\Users\\AA\\Desktop\\test\\苏丹测试遥测帧.txt");
            InputStreamReader inputReader = new InputStreamReader(new FileInputStream(file));
            BufferedReader bf = new BufferedReader(inputReader);
            // 按行读取字符串
            String str;
            while ((str = bf.readLine()) != null) {
                log.info("send {}", str);
                ThreadUtil.safeSleep(1000);
                // 异步推送至MQ进行遥测数据解析,默认三秒超时
//                TcpDataMessage tcpData = new TcpDataMessage(satelliteId, str, true);
//                ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, tcpData);
            }
            bf.close();
            inputReader.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return "111111";
    }

    /**
     * 使用本地文件进行遥测回放，测试用
     * 
     * @param satelliteId
     *            卫星ID
     * @return 没有意义的字符串
     */
    @RequestMapping(value = "/testPush", method = RequestMethod.POST)
    public void testPush() {
        StringBuffer content = new StringBuffer();
        for (int index = 0; index < 4000; index++) {
            content.append(String.format("%07d", index));
        }
        WebSocketMessage message = new WebSocketMessage(WebSocketPushEnum.INSTRUCTION, "", content.toString());
        InfoWebSocket.onMessage(message);
    }

}
