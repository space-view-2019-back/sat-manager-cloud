package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.dto.QueryPackageDTO;
import com.ht.cloud.entity.STmpkgblock;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
@DS("#ait-ds")
public interface STmpkgblockMapper extends BaseMapper<STmpkgblock> {

    @Select("<script>"+
            "select * from S_TMPkgBlock where  st_itime BETWEEN  #{query.startTime} AND #{query.endTime}"
            +" <if test='null != query.flag'>" +
            " and st_flag = #{query.flag}"
            +"</if>"
            +" <if test='null != query.error'>" +
            " and is_error = #{query.error}"
            +"</if>"
            +" <if test='null != query.pkgCodeSet'>"
            + " and st_code in  "
            + " <foreach collection='query.pkgCodeSet' item='code' open='(' separator=',' close=')'>"
            + " #{code}"
            + " </foreach> </if>" +
            " order by st_itime desc"
            + "</script>")
    List<STmpkgblock> listPage(@Param("query") QueryPackageDTO query);
}
