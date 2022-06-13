package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.dto.user.QueryUserDTO;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.SUser;

import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface ISUserService extends IService<SUser> {

    List<SUser> getUser(Long roleId);

    List<SUser> queryAllUser(Page<SServiceLog> pageInfo);

    Page<SUser> listPage(QueryUserDTO query);

    List<String> getUserSourceList();
}
