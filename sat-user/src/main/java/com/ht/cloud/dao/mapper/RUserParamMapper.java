package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.RUserParam;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
public interface RUserParamMapper extends BaseMapper<RUserParam> {

    @Select("SELECT DISTINCT\n" +
            "\tuser_id,\n" +
            "\tsatellite_id \n" +
            "FROM\n" +
            "\tr_user_param \n" +
            "WHERE\n" +
            "\tsatellite_id = #{satelliteId}")
    List<RUserParam> queryUserSat(Long satelliteId);

    @Select("SELECT DISTINCT satellite_id from r_user_param where user_id = #{userId}")
    List<Long> querySatelliteIds(Long userId);
}
