package com.ht.cloud.service.impl;

import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.AuthConstant;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.constant.RocketMQGlobalConstant;
import com.ht.cloud.dao.mapper.SUserMapper;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.SUser;
import com.ht.cloud.enums.OauthGrantType;
import com.ht.cloud.enums.ServiceLogTypeEnum;
import com.ht.cloud.enums.UserStatusEnum;
import com.ht.cloud.service.AuthFeignService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISUserService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceLogUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
@Service
public class SUserServiceImpl extends ServiceImpl<SUserMapper, SUser> implements ISUserService {

    @Autowired
    SUserMapper userMapper;

    @Autowired
    AuthFeignService authFeignService;

    @Autowired
    IRedisService redisService;

    @Override
    public void resetPassword(Long id, String newPassword) {
        userMapper.resetPassword(id, newPassword);
    }

    @Override
    public SUser register(SUser user) {
        user.setCreateTime(LocalDateTime.now());
        user.setStatus(UserStatusEnum.ENABLED.getStatus());
        /* 查询是否存在相同用户名用户 */
        Integer count = this.lambdaQuery().eq(SUser::getUsername, user.getUsername()).count();
        if (count > 0) {
            return null;
        }
        /* 对密码进行加密操作 */
        user.setPassword(BCrypt.hashpw(user.getPassword()));
        this.save(user);
        return user;
    }

    @Override
    public CommonResponse login(SUser user, SUser user1) {
        String username = user.getUsername();
        String password = user.getPassword();
        if (StrUtil.isBlank(username) || StrUtil.isBlank(password)) {
            return CommonResponse.error("用户名或密码为空！");
        }
        Map<String, String> params = new HashMap<String, String>() {{
            put("client_id", AuthConstant.CLIENT_ID);
            put("client_secret", AuthConstant.CLIENT_SECRET);
            put("grant_type", OauthGrantType.PASSWORD.getGrantType());
            put("username", username);
            put("password", password);
        }};
        user1.setLoginTime(LocalDateTime.now());
        userMapper.updateById(user1);
        //记录用户登录日志
        String data = new SimpleDateFormat("yyyy" + "年" + "MM" + "月" + "dd" + "日" + "hh" + "点" + "mm" + "分" + "ss" + "秒").format(new Date());
        SServiceLog log = ServiceLogUtil.getLogInfo(ServiceLogTypeEnum.USER_LOGIN,
                JacksonUtil.toJsonString("用户:" + username + " 在" + data + "登录系统"), user1.getId(),null);
        ServiceUtil.util.rocketMQService.asyncSend(RocketMQGlobalConstant.TOPIC_SERVICE_LOG_MSG, log);
        return authFeignService.getAccessToken(params);
    }

    @Override
    public SUser getEntityByCache(Long id) {
//        String redisKey = String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BSATELLITE_EN_NAME, id);
//        Object redisObj = redisService.get(redisKey);
//        if (ObjectUtils.isEmpty(redisObj)) {
//            SUser user = lambdaQuery().eq(SUser::getId, id).one();
//            String objJson = JacksonUtil.toJsonString(user);
//            redisService.set(redisKey, redisObj);
//            redisService.set(String.format(RedisGlobalConstant.HASH_SMC_INFORMATION_BSATELLITE_EN_NAME, user.getId()), objJson);
//            return user;
//        }
//        return JacksonUtil.parseObject(redisObj.toString(), SUser.class);
        return null;
    }

    @Override
    public List<SUser> queryAllUser(Page<SServiceLog> pageInfo) {
        return userMapper.queryAllUser(pageInfo);
    }
}
