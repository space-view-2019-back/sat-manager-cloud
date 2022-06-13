package com.ht.cloud.controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alibaba.druid.util.StringUtils;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.DingTalkMessage;
import com.ht.cloud.bo.UserLogInfoBO;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dto.user.QueryUserDTO;
import com.ht.cloud.dto.user.UserDTO;
import com.ht.cloud.entity.DEnumerate;
import com.ht.cloud.entity.SRole;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.DingTalkLogEnum;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.UserStatusEnum;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.service.ISRoleService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.utils.AuthUtil;
import com.ht.cloud.utils.DingDingUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.vo.DepartmentInfoVo;
import com.ht.cloud.vo.SelectVo;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.http.HttpUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("user")
@RefreshScope
public class UserController {

    @Autowired
    private ISUserService userService;

    @Autowired
    private ISRoleService roleService;

    @Autowired
    private IDEnumerateService enumerateService;

    
    @RequestMapping("/getPlatToken")
    public CommonResponse<Object> getPlatToken(HttpServletRequest request) {
        DEnumerate reqEnumCfg =  enumerateService.lambdaQuery().eq(DEnumerate::getLabel, "PLAT_TOKEN_REQ_URL").one();
        if(ObjectUtil.isEmpty(reqEnumCfg)) {
            return  CommonResponse.error("数据平台配置错误");
        }
        String roken = AuthUtil.getUserToken(request);
        //数据平台内置签名
        String sign = "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9.eyJ1c2VyX25hbWUiOiJ0ZXN0Iiwic2NvcGUiOlsiYWxsIl0sImlkIjoxLCJleHAiOjE2NDY5NjY0NTksImF1dGhvcml0aWVzIjpbIjEiXSwianRpIjoiMzVkYThhMjYtMDE4OC00NzI1LThmMjctMWU0NWZkOGY0MzY2IiwiY2xpZW50X2lkIjoic2F0LW1hbmFnZXIifQ.X1wLwOCMIXNT3Fivi8oUWbQRF0IL3fsYH";
        SUser user = userService.getById(AuthUtil.getUserInfo(roken).getId());
        Map<String, Object> paramMap = new HashMap<>();
        paramMap.put("nick_name", user.getNickname());
        paramMap.put("token", roken);
        paramMap.put("sign", sign);
        paramMap.put("grant_type", "other_platfrom");
        paramMap.put("client_id", "sat_manager");
        paramMap.put("client_secret", "sat_secret");
        try {
            String reqRet = HttpUtil.post(reqEnumCfg.getValue(), paramMap);
            JSONObject jsonObj = JSONObject.parseObject(reqRet);
            return CommonResponse.success(jsonObj.getJSONObject("info").getString("token"));
        }catch (Exception e) {
           log.error(e.getMessage(),e);
        }
        return  CommonResponse.error("数据平台TOKEN获取失败，请稍后再试..");
    }
    
    
    /**
     * 查询当前登录用户的信息
     *
     * @param request 请求
     * @return 用户信息
     */
    @GetMapping("/getUserInfo")
    public CommonResponse<Object> getUserInfo(HttpServletRequest request) {
        /* 获取当前用户 */
        Long userId = AuthUtil.getUserInfo(request).getId();
        SUser curUser = userService.lambdaQuery().select(SUser::getNickname,SUser::getUsername).eq(SUser::getId, userId).one();
        return CommonResponse.success(curUser);
    }


    /**
     * 获取所有用户列表
     */
    @PostMapping(value = "/getUserListByPage")
    public CommonResponse<Page<SUser>> getUserListByPage(@RequestBody QueryUserDTO query) {
        return CommonResponse.success(userService.listPage(query));
    }
    
    /**
     * 通过手机号获取部门信息
     */
    @GetMapping(value = "/getUserDepartmentInfo")
    public CommonResponse<DepartmentInfoVo> getUserSourceList(@RequestParam(name = "mobile") String mobile) {
        //通过钉钉API用手机号获取到部门的信息
        return CommonResponse.success(DingDingUtil.dingUtil.getDingDingUserInfo(mobile));
    }
    
    /**
     * 获取用户来源列表
     */
    @GetMapping(value = "/getUserSourceList")
    public CommonResponse<List<SelectVo>> getUserSourceList() {
        List<SelectVo> ret = new ArrayList<>();
        List<String> srcList =  userService.getUserSourceList();
        if(CollectionUtil.isNotEmpty(srcList)) {
            srcList.forEach(item->{
               ret.add(new SelectVo(item, item)); 
            });
        }
        return CommonResponse.success(ret);
    }

    /**
     * 创建或更新用户
     */
    @PostMapping(value = "/saveOrUpdate")
    public CommonResponse<Object> createOrUpdateUser(HttpServletRequest request, @Valid @RequestBody UserDTO operUser) {
        /* 判断是否为新建用户 */
        Long userId = operUser.getId();
        SUser user = new SUser();
        if (ObjectUtil.isEmpty(userId)) { // 新建用户
            BeanUtil.copyProperties(operUser,user);
            user.setPassword(new BCryptPasswordEncoder().encode(user.getPassword()));
            user.setCreateTime(LocalDateTime.now());
            user.setStatus(UserStatusEnum.ENABLED);
            userService.save(user);
        } else { 
            user =  userService.getById(userId);
            if(ObjectUtil.isEmpty(user)) {
                return CommonResponse.error("ID错误");
            }
            BeanUtil.copyProperties(operUser,user,"password");
            // 修改用户
            if (StrUtil.isNotEmpty(operUser.getPassword())) {
                user.setPassword(new BCryptPasswordEncoder().encode(operUser.getPassword()));
            }
            this.userService.updateById(user);
        }
        /* 推送至日志MQ */
        Long operUserId = AuthUtil.getUserInfo(request).getId();// 获取此时操作的用户ID
        UserLogInfoBO logInfo = new UserLogInfoBO(user.getId(), user.getNickname(), LocalDateTime.now(), "信息创建成功");
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_MANAGE, logInfo, user.getId(), null, operUserId);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.CONSUMER_SERVICE_LOG_MSG_GROUP, log);
        return CommonResponse.success();
    }




    /**
     * 排布任务提醒
     */
    @RequestMapping("/taskRemind")
    public CommonResponse<Object> taskRemind(@RequestParam Long satId, @RequestParam String satName) {
        SRole role = roleService.lambdaQuery().eq(SRole::getRoleName, "运管人员").one();
        if (null == role) {
            return CommonResponse.error("未找到运管人员角色");
        }
        List<SUser> userList = userService.getUser(role.getId());
        if (CollectionUtil.isEmpty(userList)) {
            return CommonResponse.error("未配置运管人员");
        }
        DingTalkMessage msg = new DingTalkMessage(satId, satName, "已无圈次任务，请注意添加",
                DingTalkLogEnum.TASK_REMIND.getValue());
        List<String> mList = new ArrayList<>();
        for (SUser sUser : userList) {
            if (!StringUtils.isEmpty(sUser.getMobile())) {
                mList.add(sUser.getMobile());
            }
        }
        if (CollectionUtil.isNotEmpty(mList)) {
            msg.setMobileList(mList);
        }
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_DING_TALK_MSG.concat(String.valueOf(msg.getSatelliteId())), msg);
        return CommonResponse.success();
    }
}
