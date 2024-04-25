package com.ht.cloud.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaMode;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.factory.netty.NettyClientFactory;
import com.ht.cloud.factory.netty.NettyHandlerFactory;
import com.ht.cloud.factory.netty.NettyServerFactory;
import com.ht.cloud.factory.netty.WebSocketFactory;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.bo.InstructionDataMessage;
import com.ht.cloud.model.bo.TelemetryReceiveBO;
import com.ht.cloud.model.entity.BProviderTcp;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.enums.InformationTypeEnum;
import com.ht.cloud.model.enums.NettyOperEnum;
import com.ht.cloud.model.enums.ProviderTcpTypeEnum;
import com.ht.cloud.model.vo.NettyMessage;
import com.ht.cloud.netty.client.NettyClient;
import com.ht.cloud.netty.server.NettyServer;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.Sm4Util;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.vo.TmFrameVo;
import com.ht.cloud.websocket.WebSocketServer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@Slf4j
@RequestMapping("/tcpService")
public class TcpServiceController {
    @Autowired
    private RocketMQService rocketMQService;

    @Autowired
    private IBProviderService providerService;

    @Autowired
    private IBProviderTcpService providerTcpService;

    @Autowired
    private IBSatelliteService satelliteService;

    @Autowired
    private IRedisService redisService;

    /**
     * tcp 服务列表
     *
     * @param satelliteId
     * @param providerId
     * @return
     */
    @RequestMapping(value = "/list", method = RequestMethod.POST)
    @SaCheckPermission(value = {"layout:TcpControl", "satelliteManagement:display", "instructionSend:display"}, mode = SaMode.OR)
    public CommonResponse<Object> list(@RequestParam(value = "satelliteId", required = false) List<Long> satelliteId, Long providerId, Boolean isDisable) {
        boolean isTestMode = ServiceUtil.instance.isTest();
        List<BProviderTcp> tcpList = providerTcpService.lambdaQuery().eq(BProviderTcp::getIsTest, isTestMode)
                .eq(ObjectUtil.isNotEmpty(isDisable), BProviderTcp::getIsDisable, isDisable)
                .in(CollectionUtil.isNotEmpty(satelliteId), BProviderTcp::getSatelliteId, satelliteId)
                .eq(ObjectUtil.isNotEmpty(providerId), BProviderTcp::getProviderId, providerId)
                .ne(BProviderTcp::getType, ProviderTcpTypeEnum.WEBSOCKET)
//            .orderByDesc(BProviderTcp::getProviderId,BProviderTcp::getSatelliteId,BProviderTcp::getType)
                .list();
        if (CollectionUtil.isEmpty(tcpList)) {
            return CommonResponse.success(tcpList);
        }
        Set<Long> satIds = tcpList.stream().map(item -> item.getSatelliteId()).collect(Collectors.toSet());
        Map<Long, BSatellite> satelliteMap = satelliteService.lambdaQuery().select(BSatellite::getId, BSatellite::getCnName)
                .in(BSatellite::getId, satIds).list().stream().collect(Collectors.toMap(item -> item.getId(), item -> item, (v1, v2) -> v1));
        tcpList.forEach(tcpInfo -> {
            tcpInfo.setTempSatellite(satelliteMap.get(tcpInfo.getSatelliteId()));
            tcpInfo.setTypeDesc(ObjectUtil.isNotEmpty(tcpInfo.getType()) ? tcpInfo.getType().getDesc() : "未知");
            tcpInfo.setProvider(providerService.getById(tcpInfo.getProviderId()));
            if (ObjectUtil.isNotEmpty(tcpInfo.getProvider())) {
                // 数据接收标识
                String receiveKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_DATA_PROVIDER_SATELLITE, tcpInfo.getProvider().getEnName(), tcpInfo.getSatelliteId(), tcpInfo.getType());
                tcpInfo.setReceive(redisService.hasKey(receiveKey));
            }
            String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, tcpInfo.getProviderId());
            tcpInfo.setConnect(null != redisService.hGet(linkKey, tcpInfo.getSatelliteId() + "@" + tcpInfo.getType()));
        });
        Collections.sort(tcpList, Comparator.comparing(BProviderTcp::isReceive).thenComparing(BProviderTcp::isReceive).thenComparing(BProviderTcp::getIsDisable));
        return CommonResponse.success(tcpList);
    }

    @RequestMapping(value = "/saveOrUpdate", method = RequestMethod.POST)
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<Object> saveOrUpdate(@RequestBody BProviderTcp data) {
        boolean isTestMode = ServiceUtil.instance.isTest();
        if (data.getIsServer()) {
            long dbCount = providerTcpService.lambdaQuery()
                    .eq(BProviderTcp::getProviderId, data.getProviderId())
                    .eq(BProviderTcp::getSatelliteId, data.getSatelliteId())
                    .eq(BProviderTcp::getHost, data.getHost())
                    .eq(BProviderTcp::getPort, data.getPort())
                    .ne(BProviderTcp::getType, data.getDataType())
                    .eq(BProviderTcp::getIsTest, isTestMode)
                    .ne(ObjectUtil.isNotEmpty(data.getId()), BProviderTcp::getId, data.getId()).count();
            if (dbCount > 0) {
                return CommonResponse.error("该配置存在/或错误，请检查");
            }
        }
        data.setIsTest(isTestMode);
        // 添加，自动连接服务
        if (ObjectUtil.isEmpty(data.getId())) {
            providerTcpService.save(data);
        } else {
            providerTcpService.updateById(data);
        }
        // 先停掉服务,再启动
        BProviderTcp dbData = providerTcpService.getById(data.getId());
        operation(dbData.getId(), NettyOperEnum.STOP.getType());

        if (!data.getIsDisable()) {
            operation(data.getId(), NettyOperEnum.START.getType());
        }
        return CommonResponse.success();
    }

    @RequestMapping(value = "/dataReceive", method = RequestMethod.POST)
    @SaCheckPermission(value = "layout:TcpControl")
    public CommonResponse<Object> dataReceive(@RequestParam Long tcpId, @RequestParam Boolean isReceive) {
        BProviderTcp dbData = providerTcpService.getById(tcpId);
        if (ObjectUtil.isEmpty(dbData)) {
            return CommonResponse.error("ID错误：" + tcpId);
        }
        dbData.setIsDisable(!isReceive);
        BSatellite satellite = satelliteService.getById(dbData.getSatelliteId());
        // 确定正在使用的TCP信息
        BProviderTcp cacheTcpInfo = ServiceUtil.instance.getTcpInfoMap().get(dbData.getHost() + StrUtil.UNDERLINE + dbData.getPort());
        String linkKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_LINKSTATUS_PROVIDER_ID, dbData.getProviderId());
        String mapKey = dbData.getSatelliteId() + "@" + dbData.getType();
        if (ObjectUtil.isNotEmpty(cacheTcpInfo)) {
            if (isReceive) {
                cacheTcpInfo.getSatelliteSet().add(satellite);
                if (ObjectUtil.isNotEmpty(NettyClientFactory.getClient(cacheTcpInfo))) {
                    redisService.hSet(linkKey, mapKey, "1");
                }
            } else {
                cacheTcpInfo.getSatelliteSet().remove(satellite);
            }
            /* 重现渲染过滤白名单 */
            cacheTcpInfo.getBaseProvider().initSatelliteMapMap();
        }
        providerTcpService.saveOrUpdate(dbData);
        return CommonResponse.success();
    }


    @RequestMapping(value = "/remove", method = RequestMethod.POST)
    @SaCheckPermission(value = "satelliteManagement:display")
    public CommonResponse<Object> remove(@RequestBody BProviderTcp data) {
        // 添加
        if (ObjectUtil.isEmpty(data.getId())) {
            return CommonResponse.error("参数错误：ID");
        }
        BProviderTcp dbData = providerTcpService.getById(data.getId());
        if (ObjectUtil.isEmpty(dbData)) {
            return CommonResponse.error("参数错误：ID");
        }
        operation(data.getId(), NettyOperEnum.STOP.getType());
        ServiceUtil.instance.getTcpInfoMap().remove(data.getHost() + StrUtil.UNDERLINE + data.getPort());
        providerTcpService.removeById(data.getId());
        return CommonResponse.success();
    }

    /**
     * 操作netty 服务
     *
     * @param serviceId 服务ID
     * @param function  1 启动,2 停止,3 重启
     * @return
     */
    @RequestMapping(value = "/operation", method = RequestMethod.POST)
    @SaCheckPermission(value = "layout:TcpControl")
    public CommonResponse<Object> operation(Long serviceId, Integer function) {
        boolean isTestMode = ServiceUtil.instance.isTest();
        BProviderTcp queryTcp = providerTcpService.lambdaQuery().eq(BProviderTcp::getIsTest, isTestMode)
                .eq(BProviderTcp::getId, serviceId)
                .eq(BProviderTcp::getIsDisable, false).one();
        if (queryTcp == null) {
            return CommonResponse.error("服务不存在或已屏蔽");
        }
        NettyOperEnum operEnum = NettyOperEnum.getEnum(function);
        if (null == operEnum) {
            return CommonResponse.error("操作错误,1 启动,2 停止,3 重启");
        }
        BProviderTcp tcpInfo = providerTcpService.groupProviderTcp(queryTcp);
        ProviderTcpTypeEnum typeEnum = tcpInfo.getType();
        switch (typeEnum) {
            case WEBSOCKET:
                WebSocketServer sockServer = WebSocketFactory.getServer(tcpInfo.getId());
                if (NettyOperEnum.START.equals(operEnum)) {
                    if (null == sockServer) {
                        new WebSocketServer(tcpInfo).start();
                    }
                    return CommonResponse.success();
                }
                if (NettyOperEnum.STOP.equals(operEnum)) {
                    if (null != sockServer) {
                        sockServer.close();
                    }
                    return CommonResponse.success();
                }
                if (NettyOperEnum.RETSART.equals(operEnum)) {
                    if (null != sockServer) {
                        sockServer.close();
                    }
                    new WebSocketServer(tcpInfo).start();
                    return CommonResponse.success();
                }
                break;
            case SEND_INSTRUCTION:
                // 先暂停队列
                ServiceUtil.instance.getTelemetryThreadCache().forEach((satelliteInfo, threadInfo) -> {
                    TelemetryReceiveBO receiveBO = threadInfo.getReceiveInfo();
                    if (receiveBO.getProviderTcp().getId().equals(tcpInfo.getId())) {
                        ServiceUtil.instance.getTelemetryPlanService().suspendSendInstructions(receiveBO.getCurrentPlan().getId(), receiveBO.getProvider().getId(), receiveBO.getSatellite());
                    }
                });
                if (tcpInfo.getIsServer()) {
                    return operationNettyServer(tcpInfo, operEnum);
                } else {
                    return operationNettyClient(tcpInfo, operEnum);
                }
            case RECEIVE_TELEMETRY:
            case RECEIVE_DATA_TRANS:
                if (tcpInfo.getIsServer()) {
                    return operationNettyServer(tcpInfo, operEnum);
                } else {
                    return operationNettyClient(tcpInfo, operEnum);
                }
        }
        return CommonResponse.success();
    }

    private CommonResponse<Object> operationNettyClient(BProviderTcp tcpInfo, NettyOperEnum operEnum) {
        NettyClient recInfo = NettyClientFactory.getClient(tcpInfo);
        if (NettyOperEnum.START.equals(operEnum)) {
            if (null == recInfo) {
                new NettyClient(tcpInfo).connect();
            }
            return CommonResponse.success();
        }
        if (NettyOperEnum.STOP.equals(operEnum)) {
            if (null != recInfo) {
                recInfo.close();
            }
            return CommonResponse.success();
        }
        if (NettyOperEnum.RETSART.equals(operEnum)) {
            if (null != recInfo) {
                recInfo.close();
            }
            new NettyClient(tcpInfo).connect();
            return CommonResponse.success();
        }
        return CommonResponse.success();
    }


    private CommonResponse<Object> operationNettyServer(BProviderTcp tcpInfo, NettyOperEnum operEnum) {
        NettyServer server = NettyServerFactory.getServer(tcpInfo.getId());
        if (NettyOperEnum.START.equals(operEnum)) {
            if (null == server) {
                new NettyServer(tcpInfo).start();
            }
            return CommonResponse.success();
        }
        if (NettyOperEnum.STOP.equals(operEnum)) {
            if (null != server) {
                server.close();
            }
            return CommonResponse.success();
        }
        if (NettyOperEnum.RETSART.equals(operEnum)) {
            if (null != server) {
                server.close();
            }
            new NettyServer(tcpInfo).start();
            return CommonResponse.success();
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
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<Boolean> sendInstruction(@RequestBody InstructionDataMessage data) {
        BProviderTcp tcpInfo = providerTcpService.getProviderTcp(data.getProviderId(), data.getSatelliteId(), ProviderTcpTypeEnum.SEND_INSTRUCTION);
        String errorMsg = "未找到相应的卫星指令发送服务.ProviderId#" + data.getProviderId() + ".SatelliteId#{}." + data.getSatelliteId();
        if (ObjectUtil.isEmpty(tcpInfo)) {
            log.info("{}", errorMsg);
            return CommonResponse.error(errorMsg);
        }
        // 匹配对应的卫星指令发送服务
        NettyClient clientInfo = NettyClientFactory.getClient(tcpInfo);
        // 匹配失败，
        if (ObjectUtil.isEmpty(clientInfo)) {
            log.info("{}", errorMsg);
            return CommonResponse.error(errorMsg);
        }
        BSatellite satellite = ServiceUtil.instance.getSatelliteService().getEntityBySatelliteId(data.getSatelliteId());
        return clientInfo.sendInstructions(data, satellite) ? CommonResponse.success()
                : CommonResponse.error("指令发送失败！");
    }

    /**
     * TCP 断线重连
     *
     * @return 执行结果 CommonResponse
     */
    @RequestMapping(value = "/reconnectServer", method = RequestMethod.POST)
    @SaCheckPermission(value = "layout:TcpControl")
    public CommonResponse<Boolean> reconnectServer(@RequestBody InstructionDataMessage data) {
        boolean isTestMode = ServiceUtil.instance.isTest();
        BProviderTcp tcpInfo = providerTcpService.getProviderTcp(data.getProviderId(), data.getSatelliteId(), ProviderTcpTypeEnum.SEND_INSTRUCTION);
        // 匹配失败，
        if (null == tcpInfo) {
            log.info("未找到相应的卫星指令配置信息.ProviderId#" + data.getProviderId() + ".SatelliteId#{}." + data.getSatelliteId());
            return CommonResponse.error("未找到相应的卫星指令配置信息.ProviderId#" + data.getProviderId() + ".SatelliteId#{}." + data.getSatelliteId());
        }
        // 匹配对应的卫星指令发送服务
        NettyClient clientInfo = NettyClientFactory.getClient(tcpInfo);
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
    @RequestMapping(value = "/test", method = {RequestMethod.POST, RequestMethod.GET})
    @SaCheckPermission(value = "内部使用")
    public CommonResponse<Boolean> testData(Long pId, Long sId, String data) {
//        pId = 2L;
//        sId = 9L;
//        data="1ACFFC1DB44711B68AB103B733C05D0A34C310000C4AD9570992899D7F579728E2775CD7048749D709D709D889BD0D5702D149D709D7093F05C709AF99D3D84309E2565709D5623009D709D709D709D709C719C81698169816C01EA7F6D722D709C7CBDB0992059C87BC9728E27766D72E8749D709D709D889BD0D5702D149D709D7093F050609AF99D3D84309EC6C5709D5623009D709D709D709D709D709C81698169816C01EA7F6D722D709DDE8D109B498D986D709D709D709D709D709D709D709D7095C1FD776D709D50BD709D50AD30CD38DD384D23ED38FD38CD387D38DD231D14ED15DE4208B07C138FD59D809D70ED82CD20F528FD65C8168DB09D40AD409B209D709D76F568FD7C0D70962A93009E7C93709C3E8D109562CD709D709D709D70AD70B28FE0A145709D709D709D709D409D5F6202542947B1BC137B009D6F64109D409D709D7978975F90AA3F60308D309D709D709D709D77DA37DF709D709D712D719D6092C8EC85C5D95C01AAC4306B406393C96B54FF191C61CDA11D3F9281BDE2ADC285D1AFF02EE83C6E1D6ED3C04D9C7A409D71BD769BF0DDDC19709B49AD99BC3A5448CD709D709D709D709D709D7095C1FD776D709D50BD709D50AD30CD38AD385D23BD38ED38CD384D38AD23DD12FD138F920911AC138FD37D709D70EC72CD10F528FD65C8168DB09D40AD409B209D709D76F568FD727D3";
        BProviderTcp tcpInfo = providerTcpService.getProviderTcp(pId, sId, ProviderTcpTypeEnum.RECEIVE_TELEMETRY);
        NettyClient clientInfo = NettyClientFactory.getClient(tcpInfo);
        BSatellite satellite = tcpInfo.getTempSatellite();
        log.info("generateTelemetryDemoData ==>> {}", clientInfo.getProviderFactory().generateTelemetryDemoData(data, satellite));
        log.info("generateAckData ==>> {}", clientInfo.getProviderFactory().generateAckData(satellite));
        log.info("generateHeartBeatData ==>> {}", clientInfo.getProviderFactory().generateHeartBeatData(satellite));
        return CommonResponse.success();
    }


    @PostMapping(value = "/receiveFrame")
    public CommonResponse<Boolean> receiveFrame(@RequestParam("data") String aesData) {
        String data = Sm4Util.decrypt(aesData);
        if (StrUtil.isEmpty(data)) {
            return CommonResponse.error("数据错误");
        }
        TmFrameVo frameVo = JacksonUtil.parseObject(data, TmFrameVo.class);
        BSatellite satellite = satelliteService.getById(frameVo.getSatelliteId());
        if (ObjectUtils.isEmpty(satellite)) {
            return CommonResponse.error("卫星ID错误");
        }
        log.info("收到供应商【{}】 遥测#{}", frameVo.getProviderId(), frameVo.getFrame());
        NettyHandlerFactory.getClient(frameVo.getProviderId(), satellite.getCnName(), ProviderTcpTypeEnum.RECEIVE_TELEMETRY)
                .channelRead0(null, new NettyMessage(InformationTypeEnum.TELEMETRY, frameVo.getSrcMark(), frameVo.getFrame(), satellite));
        return CommonResponse.success();
    }


}
