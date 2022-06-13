package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.BSatellite;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
public interface BSatelliteMapper extends BaseMapper<BSatellite> {

    @Select("<script>"
        + "select * from b_satellite where id in(select DISTINCT (rr.satellite_id)  from r_role rr where rr.template_id in "
        + "<foreach collection='roleIds' item='id' open='(' separator=',' close=')'>"
        + " #{id}"
        + "</foreach>"
        + ") </script>") 
    List<BSatellite> getAssignSatByRoleId(@Param("roleIds") List<Long> roleIds);

}
