package com.ht.cloud.service;

import com.ht.cloud.entity.RRoleParam;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-12
 */
public interface IRRoleParamService extends IService<RRoleParam> {

    List<Long> queryUserParam(Long userId);
}
