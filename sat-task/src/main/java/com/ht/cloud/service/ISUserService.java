package com.ht.cloud.service;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.SUser;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
public interface ISUserService extends IService<SUser> {
    /**
     * 获取SUser是否存在的优化方式
     */
    Integer isExist(Wrapper<SUser> queryWrapper);
    
    List<SUser> getUserByRoleId(Long roleId);

    SUser getUser(Long caretakerUserId);
    
}
