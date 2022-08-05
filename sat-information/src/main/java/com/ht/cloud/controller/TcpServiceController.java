package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.NettyOperEnum;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.factory.netty.NettyClientFactory;
import com.ht.cloud.factory.netty.NettyServerFactory;
import com.ht.cloud.factory.netty.WebSocketFactory;
import com.ht.cloud.netty.client.BaseClient;
import com.ht.cloud.netty.client.instruction.BaseInstructionClient;
import com.ht.cloud.netty.client.receive.BaseReceiveClient;
import com.ht.cloud.netty.server.NettyServer;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IBProviderTcpService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.RocketMQService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.MarkdownUtil;
import com.ht.cloud.utils.NumberUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.websocket.WebSocketServer;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

@RestController
@Slf4j
@RequestMapping("/tcpService")
public class TcpServiceController {
    @Autowired
    public RocketMQService rocketMQService;

    @Autowired
    public IBProviderService providerService;
    
    @Autowired
    public IBProviderTcpService providerTcpService;
    
    @Autowired
    public IBSatelliteService satelliteService;
    
    /**
     * tcp 服务列表
     * @param satelliteId
     * @param providerId
     * @return
     */
    @RequestMapping(value = "/list", method = RequestMethod.POST)
    public CommonResponse<Object> list(Long satelliteId, Long providerId, Boolean isDisable) {
        boolean isTestMode = ServiceUtil.util.isTest();
        List<BProviderTcp> tcpList = providerTcpService.lambdaQuery().eq(BProviderTcp::getIsTest, isTestMode)
            .eq(ObjectUtil.isNotEmpty(isDisable), BProviderTcp::getIsDisable, isDisable)
            .eq(ObjectUtil.isNotEmpty(satelliteId), BProviderTcp::getSatelliteId, satelliteId)
            .eq(ObjectUtil.isNotEmpty(providerId), BProviderTcp::getProviderId, providerId)
//            .ne(BProviderTcp::getType, ProviderTcpTypeEnum.RECEIVE_DATA.getType())
            .list();
        tcpList.forEach(tcpInfo->{
            ProviderTcpTypeEnum typeEnum = ProviderTcpTypeEnum.getEnum(tcpInfo.getType());
            tcpInfo.setTypeDesc(typeEnum.getDesc());
            tcpInfo.setProvider(providerService.getById(tcpInfo.getProviderId()));
            String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, tcpInfo.getProviderId());
            tcpInfo.setConnect(null != ServiceUtil.util.redisService.hGet(linkKey, tcpInfo.getSatelliteId()+"@"+tcpInfo.getType()));
        });
        return CommonResponse.success(tcpList);
    }
    
    @RequestMapping(value = "/saveOrUpdate", method = RequestMethod.POST)
    public CommonResponse<Object> saveOrUpdate(@RequestBody BProviderTcp data) {
        boolean isTestMode = ServiceUtil.util.isTest();
        if (data.getIsServer()) {
            int dbCount = providerTcpService.lambdaQuery().eq(BProviderTcp::getSatelliteId, data.getSatelliteId())
                .eq(BProviderTcp::getProviderId, data.getProviderId()).eq(BProviderTcp::getHost, data.getHost())
                .eq(BProviderTcp::getPort, data.getPort()).eq(BProviderTcp::getPort, data.getPort())
                .eq(BProviderTcp::getIsServer, data.getIsServer())
                .eq(BProviderTcp::getIsTest, isTestMode)
                .ne(ObjectUtil.isNotEmpty(data.getId()), BProviderTcp::getId, data.getId()).count();
            if (dbCount > 0) {
                return CommonResponse.error("该配置已经存在，请检查");
            }
        }
        //添加，自动连接服务
        if(ObjectUtil.isEmpty(data.getId())) {
            providerTcpService.save(data);
        }else {
            //更新，先停掉服务,再启动
            BProviderTcp dbData =   providerTcpService.getById(data.getId());
            if(ObjectUtil.isEmpty(dbData)) {
                return  CommonResponse.error("参数错误：ID");
            }
            operation(dbData.getId(), NettyOperEnum.STOP.getType());
            providerTcpService.updateById(data);
        }
        //没有禁用，直接启动服务
        if(!data.getIsDisable()) {
            operation(data.getId(), NettyOperEnum.START.getType());
            if (ProviderTcpTypeEnum.RECEIVE_TELEMETRY.getType().equals(data.getType())) {
                data.setSatellite(satelliteService.getById(data.getSatelliteId()));
                data.setProvider(providerService.getById(data.getProviderId()));
                ServiceUtil.util.getTcpInfoMap().put(data.getId(), data);
            }
        }
        return CommonResponse.success();
    }
    
    @RequestMapping(value = "/remove", method = RequestMethod.POST)
    public CommonResponse<Object> remove(@RequestBody BProviderTcp data) {
        //添加
        if(ObjectUtil.isEmpty(data.getId())) {
            return  CommonResponse.error("参数错误：ID");
        }
        BProviderTcp dbData =   providerTcpService.getById(data.getId());
        if(ObjectUtil.isEmpty(dbData)) {
            return  CommonResponse.error("参数错误：ID");
        }
        operation(data.getId(), NettyOperEnum.STOP.getType());
        ServiceUtil.util.getTcpInfoMap().remove(data.getId());
        providerTcpService.removeById(data.getId());
        return CommonResponse.success();
    }
    
    /**
     * 操作netty 服务
     * @param serviceId  服务ID
     * @param function 1 启动,2 停止,3 重启
     * @return
     */
    @RequestMapping(value = "/operation", method = RequestMethod.POST)
    public CommonResponse<Object> operation(Long serviceId,Integer function) {
        boolean isTestMode = ServiceUtil.util.isTest();
        BProviderTcp tcpInfo = providerTcpService.lambdaQuery().eq(BProviderTcp::getIsTest, isTestMode)
            .eq( BProviderTcp::getId, serviceId).one();
        if(tcpInfo == null) {
           return CommonResponse.error("服务不存在");
        }
        NettyOperEnum operEnum = NettyOperEnum.getEnum(function);
        
        if(null == operEnum) {
            return CommonResponse.error("操作错误,1 启动,2 停止,3 重启");
        }
        tcpInfo.setSatellite(satelliteService.getById(tcpInfo.getSatelliteId()));
        tcpInfo.setProvider(providerService.getById(tcpInfo.getProviderId()));
        ProviderTcpTypeEnum typeEnum = ProviderTcpTypeEnum.getEnum(tcpInfo.getType());
        if(tcpInfo.getIsServer()) {
            switch (typeEnum) {
                case WEBSOCKET:
                    WebSocketServer sockServer = WebSocketFactory.getServer(tcpInfo.getId());
                    if(NettyOperEnum.START.equals(operEnum)) {
                        if(null == sockServer) {
                            new WebSocketServer(tcpInfo).start();
                        }
                        return CommonResponse.success();
                    }
                    if(NettyOperEnum.STOP.equals(operEnum)) {
                        if(null != sockServer) {
                            sockServer.close();
                        }
                        return CommonResponse.success();
                    }
                    if(NettyOperEnum.RETSART.equals(operEnum)) {
                        if(null != sockServer) {
                            sockServer.close();
                        }
                        new WebSocketServer(tcpInfo).start();
                        return CommonResponse.success();
                    }
                    break;
                default:
                    NettyServer server = NettyServerFactory.getServer(tcpInfo.getId());
                    if(NettyOperEnum.START.equals(operEnum)) {
                        if(null == server) {
                            new NettyServer(tcpInfo).start();
                        }
                        return CommonResponse.success();
                    }
                    if(NettyOperEnum.STOP.equals(operEnum)) {
                        if(null != server) {
                            server.close();
                        }
                        return CommonResponse.success();
                    }
                    if(NettyOperEnum.RETSART.equals(operEnum)) {
                        if(null != server) {
                            server.close();
                        }
                        new NettyServer(tcpInfo).start();
                        return CommonResponse.success();
                    }
                    break;
            }
        } else {
            switch (typeEnum) {
                case SEND_INSTRUCTION:
                    BaseClient insInfo = NettyClientFactory.getClient(tcpInfo.getId());
                    if(NettyOperEnum.START.equals(operEnum) ) {
                        if(null == insInfo) {
                            new BaseInstructionClient(tcpInfo).connect();
                        }
                        return CommonResponse.success();
                    }
                    if(NettyOperEnum.STOP.equals(operEnum)) {
                        if(null != insInfo) {
                            insInfo.close();
                        }
                        return CommonResponse.success();
                    }
                    if(NettyOperEnum.RETSART.equals(operEnum)) {
                        if(null != insInfo) {
                            insInfo.close();
                        }
                        new BaseInstructionClient(tcpInfo).connect();
                        return CommonResponse.success();
                    }
                    break;
                default:
                    BaseClient recInfo = NettyClientFactory.getClient(tcpInfo.getId());
                    if(NettyOperEnum.START.equals(operEnum)) {
                        if(null == recInfo) {
                            new BaseReceiveClient(tcpInfo).connect();
                        }
                        return CommonResponse.success();
                    }
                    if(NettyOperEnum.STOP.equals(operEnum)) {
                        if(null != recInfo) {
                            recInfo.close();
                        }
                        return CommonResponse.success();
                    }
                    if(NettyOperEnum.RETSART.equals(operEnum)) {
                        if(null != recInfo) {
                            recInfo.close();
                        }
                        new BaseReceiveClient(tcpInfo).connect();
                        return CommonResponse.success();
                    }
                    break;
            }
        }
        return CommonResponse.success();
    }
    
    

    /**
     * 发送指令到地面站
     *
     * @param data 指令对象
     * @return 执行结果 CommonResponse
     */
    @RequestMapping(value = "/sendInstruction", method = RequestMethod.POST)
    public CommonResponse<Boolean> sendInstruction(@RequestBody InstructionDataMessage data) {
        BProviderTcp tcpInfo =  providerTcpService.getProviderTcp(data.getProviderId(), data.getSatelliteId(),2,ServiceUtil.util.isTest());
        // 匹配失败，
        if (null == tcpInfo) {
            //遥测遥控使用一个端口
            tcpInfo =  providerTcpService.getProviderTcp(data.getProviderId(), data.getSatelliteId(),1,ServiceUtil.util.isTest());
            if(tcpInfo == null) {
                log.info("未找到相应的卫星指令配置信息.ProviderId#" + data.getProviderId() + ".SatelliteId#{}." + data.getSatelliteId());
                return CommonResponse.error("未找到相应的卫星指令配置信息.ProviderId#" + data.getProviderId() + ".SatelliteId#{}." + data.getSatelliteId());
            
            }
        }
        // 匹配对应的卫星指令发送服务
        BaseClient clientInfo = NettyClientFactory.getClient(tcpInfo.getId());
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
        BProviderTcp tcpInfo =  providerTcpService.getProviderTcp(data.getProviderId(), data.getSatelliteId(),2,ServiceUtil.util.isTest());
        // 匹配失败，
        if (null == tcpInfo) {
            log.info("未找到相应的卫星指令配置信息.ProviderId#" + data.getProviderId() + ".SatelliteId#{}." + data.getSatelliteId());
            return CommonResponse.error("未找到相应的卫星指令配置信息.ProviderId#" + data.getProviderId() + ".SatelliteId#{}." + data.getSatelliteId());
        }
        // 匹配对应的卫星指令发送服务
        BaseClient clientInfo = NettyClientFactory.getClient(tcpInfo.getId());
        // 匹配失败，
        if (null == clientInfo) {
            return CommonResponse.error("未找到相应的卫星指令发送服务.ProviderId#" + data.getProviderId() + ".SatelliteId#{}." + data.getSatelliteId());
        }
        // 断线重连
        clientInfo.reconnect();
        return CommonResponse.success();
    }
    
    /**
     * TCP 断线重连
     *
     * @return 执行结果 CommonResponse
     */
    @RequestMapping(value = "/test",  method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Boolean> testData(Long pId,Long sId,String data) {
//        pId = 2L;
//        sId = 9L;
//        data="1ACFFC1DB44711B68AB103B733C05D0A34C310000C4AD9570992899D7F579728E2775CD7048749D709D709D889BD0D5702D149D709D7093F05C709AF99D3D84309E2565709D5623009D709D709D709D709C719C81698169816C01EA7F6D722D709C7CBDB0992059C87BC9728E27766D72E8749D709D709D889BD0D5702D149D709D7093F050609AF99D3D84309EC6C5709D5623009D709D709D709D709D709C81698169816C01EA7F6D722D709DDE8D109B498D986D709D709D709D709D709D709D709D7095C1FD776D709D50BD709D50AD30CD38DD384D23ED38FD38CD387D38DD231D14ED15DE4208B07C138FD59D809D70ED82CD20F528FD65C8168DB09D40AD409B209D709D76F568FD7C0D70962A93009E7C93709C3E8D109562CD709D709D709D70AD70B28FE0A145709D709D709D709D409D5F6202542947B1BC137B009D6F64109D409D709D7978975F90AA3F60308D309D709D709D709D77DA37DF709D709D712D719D6092C8EC85C5D95C01AAC4306B406393C96B54FF191C61CDA11D3F9281BDE2ADC285D1AFF02EE83C6E1D6ED3C04D9C7A409D71BD769BF0DDDC19709B49AD99BC3A5448CD709D709D709D709D709D7095C1FD776D709D50BD709D50AD30CD38AD385D23BD38ED38CD384D38AD23DD12FD138F920911AC138FD37D709D70EC72CD10F528FD65C8168DB09D40AD409B209D709D76F568FD727D3";
        BProviderTcp tcpInfo =  providerTcpService.getProviderTcp(pId,sId,1,ServiceUtil.util.isTest());
        BaseClient clientInfo = NettyClientFactory.getClient(tcpInfo.getId());
        log.info("generateTelemetryDemoData ==>> {}",clientInfo.getProviderFactory().generateTelemetryDemoData(data));
        log.info("generateAckData ==>> {}",clientInfo.getProviderFactory().generateAckData());
        log.info("generateHeartBeatData ==>> {}",clientInfo.getProviderFactory().generateHeartBeatData());
        return CommonResponse.success();
    }
    
    private Long count(JSONArray json, Integer num) {
        Long sum = 0L;
        for (int index = 0; index < json.size(); index++) {
            if (num.equals(json.get(index))) {
                sum++;
            }
        }
        return sum;
    }
    
    
    private void sendTelemetrySummary(BSatellite satellite, Long telemetryPlanId,LocalDateTime start,LocalDateTime end) {
        try {
            //获取遥测帧统计信息
            CommonResponse<Object> retObj =  ServiceUtil.util.satTelemetryFeignService.queryFrameQualityData(satellite.getId(), telemetryPlanId);
            if(!(retObj.getInfo() instanceof List)) {
                JSONObject retJson = JSONObject.parseObject(JacksonUtil.toJsonString(retObj.getInfo()));
                if(retJson.containsKey("emptyCountList")) {
                   Long emptyCount = count(retJson.getJSONArray("emptyCountList"),1),
                       rightCount = count(retJson.getJSONArray("rightCountList"),1),
                       wrongCount = count(retJson.getJSONArray("wrongCountList"),1),
                       totoal = emptyCount+rightCount+wrongCount;
                   
                   StringBuffer content = new StringBuffer();
                   content.append("#### "+telemetryPlanId+"圈次统计").append("\n\n")
                   .append(MarkdownUtil.generateBoldContent("开始时间")+"  ").append(DateUtil.formatByDefault(start)).append("\n\n")
                   .append(MarkdownUtil.generateBoldContent("结束时间")+"  ").append(DateUtil.formatByDefault(end)).append("\n\n").append("|标题1|标题2|标题3|"
                       + "|-|-|-|"
                       + "|1|2|3|");
                   
//                   content.append("**遥测帧质量图：**：\n\n");
//                   DefaultPieDataset pds = new DefaultPieDataset();
//                   pds.setValue("有效帧", rightCount);
//                   pds.setValue("空帧", emptyCount);
//                   pds.setValue("误码帧", wrongCount);
//                   String fileName = telemetryPlanId+".jpg";
//                   String filePath = "d:/"+fileName;
//                   JFreeChartUtil.createPieChart(pds,telemetryPlanId,filePath);
//                   String url= HWOBSUtil.multipartUpload("qxsjcloud", "frame_img/"+fileName, filePath).getObjectUrl();
//                   content.append("![screenshot]("+url+")");
                   
                   content.append(MarkdownUtil.generateBoldContent("总收到遥测帧")+"  ").append(totoal).append("\n\n")
                   .append("> 有效帧：").append(NumberUtil.percentage(rightCount, totoal)).append("\n\n")
                   .append("> 空帧：").append(NumberUtil.percentage(emptyCount, totoal)).append("\n\n")
                   .append("> 误码帧：").append(NumberUtil.percentage(wrongCount, totoal)).append("\n\n");
                   
                   List<RTelemetryPlanInstruction> insLIst =  ServiceUtil.util.telemetryPlanInstructionService.lambdaQuery().eq(RTelemetryPlanInstruction::getTelemetryPlanId, telemetryPlanId)
                       .ne(RTelemetryPlanInstruction::getSendStatus,InstructionStatusEnum.REMOVE.getStatus()).orderByAsc(RTelemetryPlanInstruction::getUpdateTime).orderByAsc(RTelemetryPlanInstruction::getInsertTime).list();
                   if(CollectionUtil.isNotEmpty(insLIst)) {
                       content.append(MarkdownUtil.generateBoldContent("上注指令总数")+"  ").append(insLIst.size()).append("\n\n");
                       for (int index = 0; index < insLIst.size(); index++) {
                           RTelemetryPlanInstruction insInfo = insLIst.get(index);
                           content.append("> ").append(index+1).append(". ").append(insInfo.getDescription()).append("").append("  (").append(insInfo.getResendCount()).append(" 次 )\n");
                       }
                   }else {
                       content.append(MarkdownUtil.generateBoldContent("当前圈次未发送指令"));
                   }
                   DingTalkMessage msg = new DingTalkMessage(satellite.getId(), satellite.getCnName(),content.toString() ,
                       DingTalkLogEnum.TELEMETRY_SUMMARY.getValue());
                   ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(msg.getSatelliteId())), msg);
                }
            }
        } catch (Exception e) {
            log.info(e.getMessage(), e);
        }
    }

}
