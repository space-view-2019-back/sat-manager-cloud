package com.ht.cloud.dao.mapper;

import java.util.List;
import java.util.Set;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.RRoleParam;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface RRoleParamMapper extends BaseMapper<RRoleParam> {

    
    @Select("SELECT '@_' || rr.satellite_id || '_' || rrp.param_id"
        + " FROM  r_role rr"
        + "    INNER JOIN r_role_param rrp ON rrp.role_id = rr.ID "
        + "WHERE rr.template_id = #{roleId} ")
    List<String> getAssignInfoByRoleId(@Param("roleId") Long roleId);

    
    @Select({"<script> SELECT '@_' || rr.satellite_id || '_' || rrp.param_id"
        + " FROM  r_role rr"
        + "    INNER JOIN r_role_param rrp ON rrp.role_id = rr.ID "
        + "WHERE rr.id in(select role_id from r_user_role where user_id = #{userId} and status = 1) "
        + "and rr.satellite_id in "
        + " <if test='null != satIds'> <foreach collection='satIds' item='id' open='(' separator=',' close=')'>"
        + " #{id}"
        + " </foreach></if> "
        + "</script>"})
    Set<String> getAssignInfoByUserId(@Param("userId") Long userId,@Param("satIds") List<Long> satIds);


    @Delete("delete from  r_role_param where"
        + " role_id in (select id from r_role where template_id = 2)"
        + " and param_id is null;")
    void deleteRoleParam(@Param("roleId") Long roleId);

}
