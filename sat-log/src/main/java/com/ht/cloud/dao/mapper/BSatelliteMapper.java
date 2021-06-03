package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.BSatellite;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-01
 */
public interface BSatelliteMapper extends BaseMapper<BSatellite> {


    List<BSatellite> querySatellite(Long satelliteId);
}
