package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.BProviderTcp;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-16
 */
public interface BProviderTcpMapper extends BaseMapper<BProviderTcp> {

    @Select("SELECT DISTINCT\n" +
            "\tprovider_id,\n" +
            "\tsatellite_id \n" +
            "FROM\n" +
            "\t\"b_provider_tcp\" \n" +
            "WHERE\n" +
            "\tis_test = FALSE")
    List<BProviderTcp> queryTestFalse();

    @Select("SELECT DISTINCT\n" +
            "\tprovider_id,\n" +
            "\tsatellite_id \n" +
            "FROM\n" +
            "\t\"b_provider_tcp\" \n" +
            "WHERE\n" +
            "\tis_test = TRUE")
    List<BProviderTcp> queryTestTrue();
}
