package com.ht.cloud.controller;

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
import com.ht.cloud.bo.SecretKey;
import com.ht.cloud.bo.hy.ReqFilePush;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BProvider;
import com.ht.cloud.entity.BProviderServiceNotify;
import com.ht.cloud.enums.SecretKeyStatusEnum;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBProviderService;
import com.ht.cloud.service.IBProviderServiceNotifyService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.feign.SatCustomized23FeignService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.SatHttpUtil;

import cn.hutool.core.collection.CollectionUtil;
import lombok.extern.slf4j.Slf4j;

@RestController
@Slf4j
@RequestMapping("/customized-23")
public class Customized23Controller {

    @Autowired
    private IRedisService redisService;
    
    @Autowired
    private IBProviderService providerService;
    
    @Autowired
    private IBProviderServiceNotifyService providerServiceNotifyService;
    
    @Autowired
    private SatCustomized23FeignService satCustomized23FeignService;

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
    public CommonResponse<Boolean> filePushNotify(@RequestParam Integer satelliteCatlogNum,
        @RequestParam String fileName, @RequestParam String fileSize, @RequestParam String filePath,
        @RequestParam String md5) {
        log.info("customized-23 通知扫描FTP satelliteCatlogNum#{},fileName#{},fileSize#{},filePath#{},md5#{}",satelliteCatlogNum,fileName,fileSize,filePath,md5);
        try {
            satCustomized23FeignService.ftpFileScan();
        } catch (Exception e) {
            log.info(e.getMessage(), e);
        }
        return CommonResponse.success();
    }
    
    
    /**
     * 3.1.6 密钥更换  -- 供应商调用
     * @param secretKey   密钥值
     * @return
     */
    @RequestMapping(value = "/secretKeyChange/notify", method = {RequestMethod.POST,RequestMethod.GET})
    public CommonResponse<Object> filePushNotify(@RequestParam String secretKey) {
        log.info("customized-23 通知更换密钥{}",secretKey);
        if (StringUtils.isEmpty(secretKey)) {
            return CommonResponse.error("密钥不能为空！！");
        }
        BProvider provider = providerService.lambdaQuery().eq(BProvider::getEnName, "HuanYu").one();
        SecretKey keyInfo  =  new SecretKey(secretKey);
        redisService.hSet(RedisGlobalConstant.HASH_SMC_INFORMATION_SECRET_KEY_PROVIDER_ID,provider.getId().toString(),JacksonUtil.toJsonString(keyInfo));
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
            }
        });
       return CommonResponse.success();
    }

}
