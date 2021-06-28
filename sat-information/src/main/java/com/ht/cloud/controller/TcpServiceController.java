package com.ht.cloud.controller;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.List;

import javax.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.TcpDataMessage;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.factory.netty.InstructionFactory;
import com.ht.cloud.factory.provider.ProviderFactory;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.TelemetryUtil;
import com.ht.cloud.utils.ThreadUtil;

import lombok.extern.slf4j.Slf4j;

@RestController
@Slf4j
@RequestMapping("/tcpService")
public class TcpServiceController {

    @Autowired
    private IDEnumerateService enumerateService;
    
    @Autowired
    private IBSatelliteService satelliteService;
    
    @Autowired
    public RocketMQService rocketMQService;
    
    @Autowired
    public IBProviderService providerService;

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
        BaseInstructionClient clientInfo = InstructionFactory.getClient(data.getProviderId(),data.getSatelliteId());
        // 匹配失败，
        if (null == clientInfo) {
            return CommonResponse.error("未找到相应的卫星指令发送服务.ProviderId#"+data.getProviderId()+".SatelliteId#{}."+data.getSatelliteId());
        }
        BSatellite satellite = ServiceUtil.util.satelliteService.getEntityBySatelliteId(data.getSatelliteId());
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
    public CommonResponse<Boolean> reconnectServer(@RequestBody InstructionDataMessage data) {
        // 匹配对应的卫星指令发送服务
        BaseInstructionClient clientInfo = InstructionFactory.getClient(data.getProviderId(),data.getSatelliteId());
        // 匹配失败，
        if (null == clientInfo) {
            return CommonResponse.error("未找到相应的卫星指令发送服务.ProviderId#"+data.getProviderId()+".SatelliteId#{}."+data.getSatelliteId());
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
    @RequestMapping(value = "/replayTelemetry-local", method = RequestMethod.POST)
    public String replayTelemetryLocal(@RequestParam("satelliteId") Long satelliteId,@RequestParam("telemetryPlanId") Long telemetryPlanId) {
        try {
            File file = new File("C:\\Users\\AA\\Desktop\\test\\0FF8A8B2-AC53-4d82-A1F6-7DBB65427533.txt");
            InputStreamReader inputReader = new InputStreamReader(new FileInputStream(file));
            BufferedReader bf = new BufferedReader(inputReader);
            // 按行读取字符串
            String str;
            int index = 1;
            while ((str = bf.readLine()) != null) {
                // log.info("send {}", str);
                // 异步推送至MQ进行遥测数据解析,默认三秒超时
                if (StringUtils.isNotEmpty(str)) {
                    ThreadUtil.safeSleep(1000);
                    TcpDataMessage tcpData = new TcpDataMessage(satelliteId, str, telemetryPlanId, true);
                    System.out.println("push>>>>>>>>>> " + index);
                    index++;
                    ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, tcpData);
                }
            }
            bf.close();
            inputReader.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        return "111111";
    }
    
    /**
     * 供应商+卫星+圈次ID 回放数据
     * @param providerId            供应商ID
     * @param satelliteId           卫星ID
     * @param telemetryPlanId       圈次ID
     * @param frameData             回放数据
     * @param interval              回放间隔
     * @return
     */
    @RequestMapping(value = "/replayTelemetry", method = RequestMethod.POST)
    public CommonResponse<Object> replayTelemetryOld(@RequestParam("providerId") Long providerId,
        @RequestParam("satelliteId") Long satelliteId, @RequestParam("telemetryPlanId") Long telemetryPlanId,
        @RequestParam("frameData") String frameData, @RequestParam("interval") Integer interval) {

        BProvider provider = providerService.lambdaQuery().eq(BProvider::getId, providerId).one();
        if (null == provider) {
            return CommonResponse.error("供应商ID错误！");
        }
        BSatellite satellite = satelliteService.getEntityBySatelliteId(satelliteId);
        if (null == satellite) {
            return CommonResponse.error("卫星ID错误！");
        }
        ProviderFactory factory = new ProviderFactory(provider);
        String regex = factory.getPramaValHex(HexUtil.toFixedLengthHexString(Long.valueOf(satellite.getStatcionCatalogNumber()),
            factory.getSatelliteConfig().getCodeLength()));
        List<String> telemetryFrameList = TelemetryUtil.getFrameListByTcpData(regex, frameData);
        if (telemetryFrameList.isEmpty()) {
            return CommonResponse.error("遥测帧不能为空！！！");
        }
        /* 开始回放 */
        CachedThreadPoolSingleton.getInstance().execute(() -> {
            try {
                DEnumerate enumerate = enumerateService.lambdaQuery()
                    .eq(DEnumerate::getLabel, "TelemetryPlaybackPushMessage").eq(DEnumerate::getStatus, 1).one();
                Boolean needPushMessage = false;
                if (null != enumerate) {
                    needPushMessage = Boolean.valueOf(enumerate.getValue());
                }
                for (String telemetryFrame : telemetryFrameList) {
                    TcpDataMessage tcpData =
                        new TcpDataMessage(satelliteId, telemetryFrame, telemetryPlanId, needPushMessage);
                    rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_TCP_DATA_MSG, tcpData);
                    ThreadUtil.safeSleep(interval);
                }
            } catch (Exception e) {
                log.error("数据回放遥测帧处理异常", e);
            }
        });
        return CommonResponse.success("正在回放 " + provider.getName() + "--" + satellite.getCnName());
    }
    
    
    @RequestMapping(value = "/test")
    public String test(HttpServletRequest request) {
        String param = request.getParameter("aa");
        log.info("HttpServletRequest Parameter value: ==>>{} ",param);
        List<String> paramList = JacksonUtil.parseObject(param, new TypeReference<List<String>>() {});
        for (String val:paramList) {
            log.info("parse  Parameter value: ==>>{} ",val);
        }
        
        return "XXXX";
    }
    
}
