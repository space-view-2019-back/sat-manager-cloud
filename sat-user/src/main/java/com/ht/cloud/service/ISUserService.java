package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.SUser;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.boot.autoconfigure.security.SecurityProperties;
import org.springframework.util.ObjectUtils;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface ISUserService extends IService<SUser> {

    void resetPassword(Long id, String newPassword);

    SUser register(SUser user);

    CommonResponse login(SUser user,SUser user1);

    SUser getEntityByCache(Long id);

    List<SUser> queryAllUser(Page<SServiceLog> pageInfo);
}
