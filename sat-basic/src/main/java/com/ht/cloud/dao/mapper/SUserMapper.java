package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.model.dto.user.QueryUserDTO;
import com.ht.cloud.model.entity.SUser;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Set;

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

    @Select("<script> select distinct(rur.user_id) from r_user_role rur where rur.role_id in(" +
            "select rrr.role_id from r_role_resource rrr where " +
            "rrr.resource_id in " +
            "<foreach collection='menuList' item='id' open='(' separator=',' close=')'>" +
            " #{id}" +
            "</foreach>) " +
            "<if test='satelliteId != null'>" +
            " and  EXISTS (select * from r_role rr where rr.id =rur.role_id and rr.satellite_id = #{satelliteId}  ) " +
            "</if></script>")
    Set<Long> getUserIdsByMenuId(@Param("menuList") List<Long> menuList, @Param("satelliteId") Long satelliteId);

}
