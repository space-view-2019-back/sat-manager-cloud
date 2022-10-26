package com.ht.cloud.dao.mapper;

import java.util.List;

import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.InstructionTypeEnum;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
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
            @Result(column = "satellite_id", property = "tempSatellite",
                    one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById")),
            @Result(column = "satellite_id", property = "satelliteId"),
            @Result(column = "provider_id", property = "providerId"),
            @Result(column = "provider_id", property = "provider",
                    one = @One(select = "com.ht.cloud.dao.mapper.BProviderMapper.selectById"))})
    @Select("select * from b_provider_tcp where  is_disable = false and is_test = #{isTest} and is_server = #{isServer} and type = #{type} order by satellite_id desc")
    List<BProviderTcp> queryProviderTcp(@Param("type") ProviderTcpTypeEnum type, @Param("isTest") Boolean isTest,
                                        @Param("isServer") Boolean isServer);

    @Select("select * from b_provider_tcp where provider_id = #{providerId} and satellite_id = #{satelliteId} and is_disable = false and is_test = #{isTest} and type = #{type} order by id desc ")
    List<BProviderTcp> getProviderTcp(@Param("providerId") Long providerId, @Param("satelliteId") Long satelliteId, @Param("type") ProviderTcpTypeEnum type, @Param("isTest") Boolean isTest);

    @Results({
            @Result(column = "satellite_id", property = "tempSatellite",
                    one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById")),
            @Result(column = "satellite_id", property = "satelliteId"),
            @Result(column = "provider_id", property = "providerId"),
            @Result(column = "provider_id", property = "provider",
                    one = @One(select = "com.ht.cloud.dao.mapper.BProviderMapper.selectById"))})
    @Select("select * from b_provider_tcp where host = #{tcpInfo.host} and port = #{tcpInfo.port}  and is_disable = #{tcpInfo.isDisable} order by satellite_id desc limit 1 offset 0")
    BProviderTcp getSingleProviderTcp(@Param("tcpInfo") BProviderTcp tcpInfo);


    @Results({
            @Result(column = "satellite_id", property = "tempSatellite",
                    one = @One(select = "com.ht.cloud.dao.mapper.BSatelliteMapper.selectById")),
            @Result(column = "satellite_id", property = "satelliteId"),
            @Result(column = "provider_id", property = "providerId"),
            @Result(column = "provider_id", property = "provider",
                    one = @One(select = "com.ht.cloud.dao.mapper.BProviderMapper.selectById"))})
    @Select("select * from b_provider_tcp where host = #{tcpInfo.host} and port = #{tcpInfo.port}  and is_disable = #{tcpInfo.isDisable} order by satellite_id desc")
    List<BProviderTcp> getProviderTcpList(@Param("tcpInfo") BProviderTcp tcpInfo);
}
