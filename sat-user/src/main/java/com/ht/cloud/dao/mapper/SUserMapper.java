package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.SUser;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface SUserMapper extends BaseMapper<SUser> {

    void resetPassword(Long id, String newPassword);

    @Select("selece * from s_user order by create_time desc")
    List<SUser> queryAllUser(@Param(Constants.WRAPPER) Page<SServiceLog> pageInfo);
}
