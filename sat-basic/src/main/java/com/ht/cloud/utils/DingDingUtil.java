package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import com.dingtalk.api.DefaultDingTalkClient;
import com.dingtalk.api.DingTalkClient;
import com.dingtalk.api.request.*;
import com.dingtalk.api.response.*;
import com.dingtalk.api.response.OapiV2UserGetResponse.UserGetResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.model.vo.DepartmentInfoVO;
import com.ht.cloud.service.IRedisService;
import com.taobao.api.ApiException;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

@Getter
@Component
public class DingDingUtil {

    private static final String APP_KEY = "dingvdwbb2y2hxuziwnw";
    private static final String APP_SECRET = "0vDWBntOpCieVH4QDk4FffLbJlv3ns9HyhPCSarbbqUfcCCzDQvfHq17flkrha1G";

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
     *
     * @return token
     * @throws ApiException
     */
    private String getAccessToken() throws ApiException {
        Object cacheToken = dingUtil.getRedisService().get(RedisGlobalConstant.STRING_SMC_USER_DINGDING_TOKEN);
        if (ObjectUtil.isEmpty(cacheToken)) {
            DingTalkClient client = new DefaultDingTalkClient("https://oapi.dingtalk.com/gettoken");
            OapiGettokenRequest request = new OapiGettokenRequest();
            request.setAppkey(APP_KEY);
            request.setAppsecret(APP_SECRET);
            request.setHttpMethod("GET");
            OapiGettokenResponse response = client.execute(request);
            cacheToken = response.getAccessToken();
            dingUtil.getRedisService().set(RedisGlobalConstant.STRING_SMC_USER_DINGDING_TOKEN, cacheToken.toString(), 4800);
        }
        return cacheToken.toString();
    }

    public List<OapiV2DepartmentListsubResponse.DeptBaseResponse> departmentListSub() throws ApiException {
        DingTalkClient client = new DefaultDingTalkClient("https://oapi.dingtalk.com/topapi/v2/department/listsub");
        OapiV2DepartmentListsubRequest req = new OapiV2DepartmentListsubRequest();
        req.setDeptId(1L);
        req.setLanguage("zh_CN");
        OapiV2DepartmentListsubResponse rsp = client.execute(req, getAccessToken());
        return rsp.getResult();
    }


    public List<OapiV2UserListResponse.ListUserResponse> getUserList(Long deptId) throws ApiException {
        DingTalkClient client = new DefaultDingTalkClient("https://oapi.dingtalk.com/topapi/v2/user/list");
        OapiV2UserListRequest req = new OapiV2UserListRequest();
        req.setDeptId(deptId);
        req.setCursor(0L);
        req.setSize(100L);
        req.setOrderField("modify_desc");
        req.setLanguage("zh_CN");
        OapiV2UserListResponse rsp = client.execute(req, getAccessToken());
        return rsp.getResult().getList();
    }


    public DepartmentInfoVO getDingDingUserInfo(String mobile) {
        try {
            String accessToken = getAccessToken(), userId = getUserId(mobile);
            DingTalkClient client = new DefaultDingTalkClient("https://oapi.dingtalk.com/topapi/v2/user/get");
            OapiV2UserGetRequest req = new OapiV2UserGetRequest();
            req.setUserid(userId);
            OapiV2UserGetResponse rsp = client.execute(req, accessToken);
            UserGetResponse userGet = rsp.getResult();
            if (ObjectUtil.isNotEmpty(userGet)) {
                return new DepartmentInfoVO(rsp.getResult().getTitle(), getDeptInfo(rsp.getResult().getDeptIdList().get(0)));
            }
        } catch (Exception e) {
        }
        return null;
    }

    public String getDeptInfo(Long deptId) throws ApiException {
        DingTalkClient client = new DefaultDingTalkClient("https://oapi.dingtalk.com/topapi/v2/department/get");
        OapiV2DepartmentGetRequest req = new OapiV2DepartmentGetRequest();
        req.setDeptId(deptId);
        OapiV2DepartmentGetResponse rsp = client.execute(req, getAccessToken());
        return rsp.getResult().getName();
    }

    public String getUserId(String mobile) throws ApiException {
        String accessToken = getAccessToken();
        DingTalkClient client = new DefaultDingTalkClient("https://oapi.dingtalk.com/topapi/v2/user/getbymobile");
        OapiV2UserGetbymobileRequest req = new OapiV2UserGetbymobileRequest();
        req.setMobile(mobile);
        OapiV2UserGetbymobileResponse rsp = client.execute(req, accessToken);
        return rsp.getResult().getUserid();
    }


    public List<Long> departmentListSubLevel(Long subDeptId) throws ApiException {
        DingTalkClient client = new DefaultDingTalkClient("https://oapi.dingtalk.com/topapi/v2/department/listsubid");
        OapiV2DepartmentListsubidRequest req = new OapiV2DepartmentListsubidRequest();
        req.setDeptId(subDeptId);
        OapiV2DepartmentListsubidResponse rsp = client.execute(req, getAccessToken());
        return rsp.getResult().getDeptIdList();
    }

}
