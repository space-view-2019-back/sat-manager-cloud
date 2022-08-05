package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.dto.user.QueryUserDTO;
import com.ht.cloud.entity.SUser;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
public interface SUserMapper extends BaseMapper<SUser> {

    Page<SUser> listPage(@Param("query") QueryUserDTO query);

    @Select("select distinct(source) from s_user ")
    List<String> getUserSourceList();

    List<SUser> getUserByRoleId(@Param("roleId") Long roleId);

    List<SUser> getUserByRoleName(@Param("roleName") String roleName,@Param("satelliteId") Long satelliteId);

}
