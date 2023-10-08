package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.RRoleParam;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Set;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface RRoleParamMapper extends BaseMapper<RRoleParam> {

    @Select("<script> SELECT 'P_' || rr.satellite_id || '_' || rrp.param_id || '_' || rrp.customized"
            + " FROM  r_role rr"
            + "    INNER JOIN r_role_param rrp ON rrp.role_id = rr.ID "
            + "WHERE rr.template_id in" +
            "<foreach collection='roleIds' item='id' open='(' separator=',' close=')'> #{id} </foreach>" +
            "and rrp.param_id is not null </script>")
    List<String> getAssignInfoByRoleIds(@Param("roleIds") List<Long> roleIds);

    @Select("<script> SELECT 'P_' || rr.satellite_id || '_' || rrp.param_id || '_' || rrp.customized"
            + " FROM  r_role rr"
            + "    INNER JOIN r_role_param rrp ON rrp.role_id = rr.ID "
            + "WHERE rr.id in" +
            "<foreach collection='roleIds' item='id' open='(' separator=',' close=')'> #{id} </foreach>" +
            " and rrp.param_id is not null </script>")
    Set<String> getAssignByRRoleIds(@Param("roleIds") List<Long> roleIds);


    @Select({"<script> SELECT case when rrp.param_id  is not null then "
            + " 'P_' || rrp.satellite_id || '_' || rrp.param_id || '_' || rrp.customized"
            + " else  'SAT' || rrp.satellite_id  end "
            + " from  r_role_param rrp where  "
            + " rrp.role_id in ( select role_id from r_user_role where user_id = #{userId} and status = 1)"
            + " <if test='null != satIds'> "
            + " and rrp.satellite_id in "
            + "<foreach collection='satIds' item='id' open='(' separator=',' close=')'>"
            + " #{id}"
            + " </foreach></if> "
            + " <if test='querySat'>"
            + " and rrp.param_id is null"
            + "</if> "
            + "</script>"})
    Set<String> getAssignInfoByUserId(@Param("userId") Long userId, @Param("querySat") Boolean querySat, @Param("satIds") List<Long> satIds);


    @Delete("delete from  r_role_param where"
            + " role_id in (select id from r_role where template_id = #{roleId})"
            + " and param_id is null")
    void deleteRoleSatParam(@Param("roleId") Long roleId);

    List<String> getRoleParam(@Param("roleIds") Set<Long> roleIds);

}
