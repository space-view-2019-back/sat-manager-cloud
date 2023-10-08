package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.BTle;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-08-04
 */
public interface BTleMapper extends BaseMapper<BTle> {

    @Select("<script> select max(id) from b_tle where " +
            "satellite_id in" +
            "<foreach collection='satelliteId' item='id' open='(' separator=',' close=')'> #{id} </foreach>" +
            "group by satellite_id" +
            "</script> ")
    List<Long> getLastTle(List<Long> satelliteId);
}
