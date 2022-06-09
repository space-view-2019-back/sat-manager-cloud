package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.dto.user.QueryUserDTO;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.entity.SUser;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface SUserMapper extends BaseMapper<SUser> {

    @Select("selece * from s_user order by create_time desc")
    List<SUser> queryAllUser(@Param(Constants.WRAPPER) Page<SServiceLog> pageInfo);

    @Select("select su.* from s_user su INNER JOIN r_user_role rur on su.id = rur.user_id and rur.role_id = #{roleId}")
    List<SUser> getUser(@Param("roleId") Long roleId);

    Page<SUser> listPage(@Param("query") QueryUserDTO query);

    @Select("select distinct(source) from s_user ")
    List<String> getUserSourceList();
}
