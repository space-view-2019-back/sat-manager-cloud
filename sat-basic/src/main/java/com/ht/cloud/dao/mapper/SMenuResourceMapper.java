package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.dto.user.FixResourceCodeDto;
import com.ht.cloud.model.entity.SMenuResource;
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
public interface SMenuResourceMapper extends BaseMapper<SMenuResource> {
    @Select("<script>"
            + "SELECT  'P_' || rr.satellite_id || '_' || rrr.resource_id "
            + "FROM r_role rr"
            + "    INNER JOIN r_role_resource rrr ON rrr.role_id = rr.ID "
            + "WHERE rr.template_id in"
            + "<foreach collection='roleIds' item='id' open='(' separator=',' close=')'>"
            + " #{id}"
            + "</foreach>"
            + " and rr.satellite_id in "
            + "<foreach collection='satIds' item='id' open='(' separator=',' close=')'>"
            + " #{id}"
            + "</foreach>"
            + "</script>")
    List<String> getAssignResourceByRoleSatellite(@Param("roleIds") List<Long> roleIds, @Param("satIds") List<Long> satIds);


    @Select("SELECT  'P_' || rr.satellite_id || '_' || rrr.resource_id "
            + "FROM r_role rr"
            + "    INNER JOIN r_role_resource rrr ON rrr.role_id = rr.ID "
            + "WHERE rr.id in(select role_id from r_user_role where user_id = #{userId} and status = 1)")
    Set<String> getAssignResourceByUser(@Param("userId") Long userId);

    @Select("<script> select sms.id from s_menu_resource  sms where sms.code in " +
            "<foreach collection='codeList' item='code' open='(' separator=',' close=')'>" +
            " #{code}" +
            "</foreach></script>")
    List<Long> getResourceId(@Param("codeList") List<String> codeList);

    List<FixResourceCodeDto> getFixResourceCodeList();

    void updateResourceCode(@Param("dataList") List<FixResourceCodeDto> resourceCodeDtoList);
}
