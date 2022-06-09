package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.RRole;

/**
 * <p>
 *  Mapper 接口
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

}
