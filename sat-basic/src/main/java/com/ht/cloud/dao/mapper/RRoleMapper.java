package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.RRole;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2022-05-26
 */
public interface RRoleMapper extends BaseMapper<RRole> {

    @Select("select   rr.template_id as templateId, "
            + "    rr.id as id, "
            + "    srt.name as roleName, "
            + "    rr.satellite_id as satelliteId  "
            + "from "
            + "    s_role_template srt, r_role rr  "
            + "where rr.template_id = srt.id order by satellite_id desc")
    List<RRole> getRoleList();

    @Select("select  "
            + "    rr.id as id, "
            + "    srt.name as roleName "
            + " from "
            + "    s_role_template srt, r_role rr  "
            + "where rr.template_id = srt.id and rr.satellite_id= #{satelliteId} order by srt.name desc")
    List<RRole> getRoleListBySatelliteId(@Param("satelliteId") Long satelliteId);

    @Select("SELECT"
            + "    * "
            + "FROM"
            + "    r_role rr "
            + "WHERE"
            + "    rr.ID IN ( SELECT rur.role_id FROM r_user_role rur WHERE rur.user_id = #{userId} )")
    List<RRole> getRoleAssignInfo(@Param("userId") Long userId);

}
