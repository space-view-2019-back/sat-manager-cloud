package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.BProvider;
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
 * @since 2021-06-21
 */
public interface BProviderMapper extends BaseMapper<BProvider> {

    @Select("<script> select id,name from b_provider bp where bp.id in(" +
            "select distinct(bs.provider_id) from b_station bs where bs.id in(" +
            "select distinct(rss.station_id) from r_satellite_station rss where rss.satellite_id in"
            + " <foreach collection='satelliteIdSet' item='id' open='(' separator=',' close=')'>"
            + " #{id}"
            + " </foreach>))"
            + "</script>")
    List<BProvider> getAuthProvider(@Param("satelliteIdSet") Set<Long> satelliteIdSet);
}
