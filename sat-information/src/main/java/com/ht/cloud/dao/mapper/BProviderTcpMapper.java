package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.One;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.BProviderTcp;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2021-05-24
 */
public interface BProviderTcpMapper extends BaseMapper<BProviderTcp> {

    @Results({
        @Result(column = "satellite_id", property = "satellite",
            one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById")),
        @Result(column = "satellite_id", property = "satelliteId"),
        @Result(column = "provider_id", property = "provider",
            one = @One(select = "com.ht.cloud.dao.mapper.BProviderMapper.selectById")),
        @Result(column = "provider_id", property = "providerId")})
    @Select("select * from b_provider_tcp where  is_disable = false and is_test = #{isTest} and is_server = #{isServer} and type = #{type} ")
    List<BProviderTcp> queryProviderTcp(@Param("type") Integer type, @Param("isTest") Boolean isTest,
        @Param("isServer") Boolean isServer);
    
    @Select("select * from b_provider_tcp where provider_id = #{providerId} and satellite_id = #{satelliteId} and is_disable = false and is_test = #{isTest} and type = #{type} order by id desc ")
    List<BProviderTcp> getProviderTcp(@Param("providerId") Long providerId, @Param("satelliteId") Long satelliteId, @Param("type") Integer type, @Param("isTest") Boolean isTest);

}
