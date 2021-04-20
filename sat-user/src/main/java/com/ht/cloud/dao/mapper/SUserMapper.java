package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.SUser;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface SUserMapper extends BaseMapper<SUser> {

    void resetPassword(Long id, String newPassword);

    SUser getUserInfo(String userCode, String password);
}
