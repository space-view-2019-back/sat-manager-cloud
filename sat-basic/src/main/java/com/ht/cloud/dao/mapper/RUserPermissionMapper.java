package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.RUserPermission;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface RUserPermissionMapper extends BaseMapper<RUserPermission> {

    @Select({"<script>"
            + "select * from r_user_permission where user_id in"
            + " <foreach collection='userIds' item='id' open='(' separator=',' close=')'> "
            + " #{id}"
            + " </foreach>" +
            "and type in" +
            "<foreach collection='types' item='id' open='(' separator=',' close=')'> #{id}" +
            "</foreach>"
            + " <if test='null != satIds'>"
            + " and satellite_id in  "
            + " <foreach collection='satIds' item='id' open='(' separator=',' close=')'>"
            + " #{id}"
            + "</foreach> "
            + "</if> "
            + "</script>"})
    List<RUserPermission> getAssignInfoByUserId(@Param("userIds") List<Long> userIds, @Param("types") List<Integer> types, @Param("satIds") List<Long> satIds);

    @Select("<script> select * from r_user_permission rup where rup.type_desc in " +
            "<foreach collection='menuList' item='id' open='(' separator=',' close=')'>" +
            " #{id}" +
            "</foreach>"+
            "<if test='satelliteId != null'>" +
            "and rup.satellite_id =#{satelliteId} </if>" +
            "and rup.type = 1" +
            "</script>")
    List<RUserPermission> getUserPermissionByMenuId(@Param("menuList") List<Long> menuList,@Param("satelliteId") Long satelliteId);

}