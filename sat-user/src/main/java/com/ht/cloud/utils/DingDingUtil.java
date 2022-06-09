 package com.ht.cloud.utils;

import javax.annotation.PostConstruct;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.dingtalk.api.DefaultDingTalkClient;
import com.dingtalk.api.DingTalkClient;
import com.dingtalk.api.request.OapiGettokenRequest;
import com.dingtalk.api.request.OapiV2DepartmentGetRequest;
import com.dingtalk.api.request.OapiV2UserGetRequest;
import com.dingtalk.api.request.OapiV2UserGetbymobileRequest;
import com.dingtalk.api.response.OapiGettokenResponse;
import com.dingtalk.api.response.OapiV2DepartmentGetResponse;
import com.dingtalk.api.response.OapiV2UserGetResponse;
import com.dingtalk.api.response.OapiV2UserGetResponse.UserGetResponse;
import com.dingtalk.api.response.OapiV2UserGetbymobileResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.vo.DepartmentInfoVo;
import com.taobao.api.ApiException;

import cn.hutool.core.util.ObjectUtil;
import lombok.Getter;

@Getter
@Component
public class DingDingUtil {
    
    private static final String APP_KEY="dingv9yyvtjv9amc0gsy";
    private static final String APP_SECRET="8kxpKRvBzIUw15cN9qEuDGpfZCPQ9hSDLaJ7i6F1r6S8Fiae8OgpV75pmGOj6WOb";
     
    @Autowired
    public IRedisService redisService;
    

    /* 用于调用 @Autowired注入的参数 */
    public static DingDingUtil dingUtil;
    
    @PostConstruct
    public void init() {
        dingUtil = this;
    }
    
    /**
     * access_token的有效期为7200秒（2小时）
     * 不能频繁调用gettoken接口，否则会受到频率拦截。
     * @return token
     * @throws ApiException 
     */
    private String getAccessToken() throws ApiException {
        Object cacheToken =  dingUtil.getRedisService().get(RedisGlobalConstant.STRING_SMC_USER_DINGDING_TOKEN);
        if(ObjectUtil.isEmpty(cacheToken)) {
            DingTalkClient client = new DefaultDingTalkClient("https://oapi.dingtalk.com/gettoken");
            OapiGettokenRequest request = new OapiGettokenRequest();
            request.setAppkey(APP_KEY);
            request.setAppsecret(APP_SECRET);
            request.setHttpMethod("GET");
            OapiGettokenResponse response  = client.execute(request);
            cacheToken =  response.getAccessToken();
            dingUtil.getRedisService().set(RedisGlobalConstant.STRING_SMC_USER_DINGDING_TOKEN, cacheToken.toString(),4800);
        }
        return cacheToken.toString();
    }
    
    public DepartmentInfoVo getDingDingUserInfo(String mobile) {
        try {
            String accessToken =  getAccessToken(),userId = getUserId(mobile);
            DingTalkClient client = new DefaultDingTalkClient("https://oapi.dingtalk.com/topapi/v2/user/get");
            OapiV2UserGetRequest req = new OapiV2UserGetRequest();
            req.setUserid(userId);
            OapiV2UserGetResponse rsp = client.execute(req, accessToken);
            UserGetResponse userGet = rsp.getResult();
            if(ObjectUtil.isNotEmpty(userGet)) {
                return new DepartmentInfoVo(rsp.getResult().getTitle(),getDeptInfo(rsp.getResult().getDeptIdList().get(0)));
            }
        }catch (Exception e) {}
        return null;
    }
    
    public String getDeptInfo(Long deptId) throws ApiException{
        DingTalkClient client = new DefaultDingTalkClient("https://oapi.dingtalk.com/topapi/v2/department/get");
        OapiV2DepartmentGetRequest req = new OapiV2DepartmentGetRequest();
        req.setDeptId(deptId);
        OapiV2DepartmentGetResponse rsp = client.execute(req, getAccessToken());
        return rsp.getResult().getName();
    }
    
    public String getUserId(String mobile) throws ApiException {
        String accessToken =  getAccessToken();
        DingTalkClient client = new DefaultDingTalkClient("https://oapi.dingtalk.com/topapi/v2/user/getbymobile");
        OapiV2UserGetbymobileRequest req = new OapiV2UserGetbymobileRequest();
        req.setMobile(mobile);
        OapiV2UserGetbymobileResponse rsp = client.execute(req, accessToken);
        return rsp.getResult().getUserid();
    }

}
