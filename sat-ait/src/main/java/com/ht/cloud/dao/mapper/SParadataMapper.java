package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.dto.QueryPackageDTO;
import com.ht.cloud.dto.QueryParamDataDTO;
import com.ht.cloud.entity.SParadata;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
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
public interface SParadataMapper extends BaseMapper<SParadata> {

    @Select("<script>"+
            "select * from S_ParaData where  stm_itime BETWEEN  #{query.startTime} AND #{query.endTime}"
            +" <if test='null != query.flag'>" +
            " and stm_flag = #{query.flag}"
            +"</if>"
            +" <if test='null != query.pkgCodeList'>"
            + " and stm_code in  "
            + " <foreach collection='pkgCodeList' item='code' open='(' separator=',' close=')'>"
            + " #{code}"
            + " </foreach> </if>" +
            " order by stm_itime desc"
            + "</script>")
    Page<SParadata> listPage(@Param("query") QueryParamDataDTO query);

}
