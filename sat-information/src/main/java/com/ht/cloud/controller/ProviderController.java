package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.InstructionDataMessage;
import com.ht.cloud.bo.SecretKey;
import com.ht.cloud.bo.hy.ReqFilePush;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderServiceNotify;
import com.ht.cloud.entity.BSecretkey;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.entity.BTelemetryPlan;
import com.ht.cloud.enums.InstructionStatusEnum;
import com.ht.cloud.enums.TaskStatusEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IBProviderServiceNotifyService;
import com.ht.cloud.service.IBSecretkeyService;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.feign.SatCustomized23FeignService;
import com.ht.cloud.utils.DateUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.SatHttpUtil;
import com.ht.cloud.utils.ServiceUtil;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.extern.slf4j.Slf4j;

@RestController
@Slf4j
@RequestMapping("/provider")
public class ProviderController {

    @Autowired
    private IRedisService redisService;
    
    @Autowired
    private IBProviderService providerService;
    
    @Autowired
    private IBStationService stationService;
    
    @Autowired
    private SatCustomized23FeignService satCustomized23FeignService;
    
    @Autowired
    private IBProviderServiceNotifyService providerServiceNotifyService;
    
    @Autowired
    private IBSecretkeyService secretkeyService;

    /**
     * 3.1.4 文件推送到达通知接口  -- 供应商调用
     * @param satelliteCatlogNum  卫星两行根数代号
     * @param fileName            文件名称
     * @param fileSize            文件大小
     * @param filePath            文件传输的完整路径
     * @param md5                 文件的MD5值
     * @return
     */
    @RequestMapping(value = "/filePush/notify", method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Boolean> filePushNotify(@RequestParam String satelliteCatlogNum,
        @RequestParam String fileName, @RequestParam Long fileSize, @RequestParam String filePath,
        @RequestParam String md5) {
        log.info("customized 通知扫描FTP satelliteCatlogNum#{},fileName#{},fileSize#{},filePath#{},md5#{}",satelliteCatlogNum,fileName,fileSize,filePath,md5);
        try {
            satCustomized23FeignService.ftpFileScan();
        } catch (Exception e) {
            log.info(e.getMessage(), e);
        }
        return CommonResponse.success();
    }
    
    
    /**
     * 3.1.6 密钥更换  -- 供应商调用
     * @param dateTime   切换日期
     * @return
     */
    @RequestMapping(value = "/secretKeyChange/notify", method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Object> secretKeyChangeNotify(String dateTime) {
        log.info("customized 通知更换密钥{}",dateTime);
        if (StringUtils.isEmpty(dateTime)) {
            return CommonResponse.error("日期不能为空！！");
        }
        try {
            LocalDateTime queryDate = LocalDateTimeUtil.parse(dateTime, "yyyy-MM-dd");
            BProvider provider = providerService.lambdaQuery().eq(BProvider::getEnName, "HuanYu").one();
            BSecretkey dbKey =  secretkeyService.lambdaQuery().eq(BSecretkey::getEffectiveTime, queryDate).eq(BSecretkey::getIsEffect, true).one();
            if(null == dbKey) {
                return CommonResponse.error("当前日期无匹配密钥，请检查。。");
            }
            SecretKey keyInfo  =  new SecretKey(dbKey.getSecretkey());
            redisService.hSet(RedisGlobalConstant.HASH_SMC_INFORMATION_SECRET_KEY_PROVIDER_ID,provider.getId().toString(),JacksonUtil.toJsonString(keyInfo));
        }catch (Exception e) {
            return CommonResponse.error("日期格式错误！！");
        }
        return CommonResponse.success();
    }
    
    @RequestMapping(value = "/notify/telemetryPlan/start", method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Object> notifyTelemetryPlanStart(Long satelliteId) {
        log.info("接收通知，查找圈次开始，卫星ID#{}",satelliteId);
        if (ObjectUtil.isEmpty(satelliteId)) {
            log.error("卫星ID不能为空");
            return CommonResponse.error("卫星ID不能为空");
        }
        LocalDateTime now = DateUtil.nowWithoutMillisecond();
        /* 找圈次 */
        List<BTelemetryPlan> plans = ServiceUtil.util.telemetryPlanService.lambdaQuery()
                .eq(BTelemetryPlan::getSatelliteId, satelliteId)
                .ge(BTelemetryPlan::getScheduledStartTime,now.minusMinutes(15))
                .le(BTelemetryPlan::getScheduledEndTime,now.plusMinutes(15))
                .isNull(BTelemetryPlan::getActualEndTime)
                .isNotNull(BTelemetryPlan::getActualStartTime)
                .eq(BTelemetryPlan::getStatus, TaskStatusEnum.NORMAL.getStatus())
                .orderByAsc(BTelemetryPlan::getScheduledStartTime).list();
        if(CollectionUtil.isEmpty(plans)) {
            log.error("未匹配到圈次需要发送的指令....");
            return CommonResponse.error("未匹配到圈次需要发送的指令"); 
        }
        BTelemetryPlan sendPlan = plans.get(0);
        BStation staInfo =  stationService.lambdaQuery().eq(BStation::getId, sendPlan.getSendStationId()).one();
        if(ObjectUtil.isEmpty(staInfo)) {
            log.error("圈次#{},未配置指令发送站",sendPlan.getId());
            return CommonResponse.error("圈次未配置指令发送站"); 
        }
        if(ObjectUtil.isEmpty(staInfo.getProviderId())) {
            log.error("站点#{}信息配置错误",staInfo.getId());
            return CommonResponse.error("站点信息配置错误"); 
        } 
        InstructionDataMessage sendData = new InstructionDataMessage();
        sendData.setProviderId(staInfo.getProviderId());
        sendData.setSatelliteId(satelliteId);
        sendData.setTelemetryPlanId(sendPlan.getId());
        sendData.setSatelliteName(satelliteId.toString());
        sendData.setDescription(DateUtil.currentSeconds()+"  PREJUDGE_GOING");
        sendData.setSendStatus(InstructionStatusEnum.PREJUDGE_GOING.getStatus());
        String statcionKey = String.format(RedisGlobalConstant.STRING_SMC_INFORMATION_RECEIVE_SATELLITE_STATION, sendData.getSatelliteId());
        redisService.set(statcionKey.concat("lock"), staInfo.getProviderId());
        redisService.set(statcionKey.concat("send"), staInfo.getBitMark());
        /* 通知指令微服务，开始执行指令队列 */
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_INSTRUCTION_STATUS_MSG, sendData);
        log.info("接口执行指令队列：卫星ID#{},ProviderID#{} 圈次指令Id#{},已推送至MQ", sendData.getSatelliteName(),staInfo.getProviderId(), sendData.getTelemetryPlanId());
        return CommonResponse.success();
    }
    
    /**
     * 文件推送到达通知接口  -- 推送至供应商
     * @param push
     * @return
     */
    @RequestMapping(value = "/info/filePush/notify", method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Boolean> infoFilePushNotify(@RequestBody List<ReqFilePush>  pushList) {
        if(CollectionUtil.isEmpty(pushList)) {
           return CommonResponse.success();
        }
        CachedThreadPoolSingleton.getInstance().execute(()->{
            Map<String, BProviderServiceNotify> serviceMap = new HashMap<>();
//            List<SServiceLog> logList = new ArrayList<>();
            for (ReqFilePush push:pushList) {
               String key = push.getFunCode().concat(push.getProviderId().toString());
               BProviderServiceNotify service = serviceMap.get(key);
               if(null == service) {
                   service = providerServiceNotifyService.lambdaQuery().eq(BProviderServiceNotify::getProviderId, push.getProviderId())
                       .eq(BProviderServiceNotify::getFunCode, push.getFunCode()).one();
                   if(null == service) {
                       continue;
                   }
               }
              String resultInfo =  SatHttpUtil.execute(service, push, String.class);
              log.info(resultInfo);
//              logList.add(ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.INFORMATION_API_PUSH, new HttpMessage(service, push, resultInfo), 0L,0L));
            }
//            ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, logList);
        });
       return CommonResponse.success();
    }

}
