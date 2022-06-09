package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.dto.user.QueryUserDTO;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.SUser;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface ISUserService extends IService<SUser> {

    void resetPassword(Long id, String newPassword);

    SUser register(SUser user);

    CommonResponse login(SUser user);

    SUser getEntityByCache(Long id);
    
    List<SUser> getUser(Long roleId);

    List<SUser> queryAllUser(Page<SServiceLog> pageInfo);

    Page<SUser> listPage(QueryUserDTO query);

    List<String> getUserSourceList();
}
