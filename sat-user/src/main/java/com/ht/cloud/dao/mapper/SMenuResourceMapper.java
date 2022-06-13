package com.ht.cloud.dao.mapper;

import java.util.List;
import java.util.Set;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.SMenuResource;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface SMenuResourceMapper extends BaseMapper<SMenuResource> {
   
    @Select("<script>"
        + "SELECT  'P_' || rr.satellite_id || '_' || rrr.resource_id "
        + "FROM r_role rr"
        + "    INNER JOIN r_role_resource rrr ON rrr.role_id = rr.ID "
        + "WHERE rr.template_id in"
        + "<foreach collection='roleIds' item='id' open='(' separator=',' close=')'>"
        + " #{id}"
        + "</foreach>"
        + "</script>") 
    List<String> getAssignResourceByRole(@Param("roleIds") List<Long> roleIds);
    
    
    @Select("SELECT  'P_' || rr.satellite_id || '_' || rrr.resource_id "
        + "FROM r_role rr"
        + "    INNER JOIN r_role_resource rrr ON rrr.role_id = rr.ID "
        + "WHERE rr.id in(select role_id from r_user_role where user_id = #{userId} and status = 1)") 
    Set<String> getAssignResourceByUser(@Param("userId") Long userId);

}
