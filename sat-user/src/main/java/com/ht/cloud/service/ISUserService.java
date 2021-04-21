package com.ht.cloud.service;

import com.ht.cloud.entity.SUser;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.CommonResponse;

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

    CommonResponse login(String username, String password);
}
