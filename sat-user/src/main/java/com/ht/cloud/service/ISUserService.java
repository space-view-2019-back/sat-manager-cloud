package com.ht.cloud.service;

import com.ht.cloud.entity.SUser;
import com.baomidou.mybatisplus.extension.service.IService;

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

    SUser getUserInfo(String userCode, String password);
}
