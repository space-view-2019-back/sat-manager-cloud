package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.RUserSubscribeBO;
import com.ht.cloud.entity.RUserSubscribe;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-29
 */
public interface RUserSubscribeMapper extends BaseMapper<RUserSubscribe> {
    @Select("SELECT DISTINCT\n" +
            "\tuser_id,\n" +
            "\tsatellite_id \n" +
            "FROM\n" +
            "\tr_user_subscribe \n" +
            "WHERE\n" +
            "\tsatellite_id = #{satelliteId}")
    List<RUserSubscribe> queryUserSat(Long satelliteId);

    @Select("SELECT DISTINCT satellite_id from r_user_subscribe where user_id = #{userId}")
    List<Long> querySatelliteIds(Long userId);

}
