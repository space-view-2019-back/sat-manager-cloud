package com.ht.cloud.service;

import com.ht.cloud.entity.SMenuResource;

import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface ISMenuResourceService extends IService<SMenuResource> {
    
    
    List<String> getAssignResourceByRole(List<Long> roleIds);

    Set<String> getAssignInfoByUserId(Long userId);
    
}
