package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.BParam;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-15
 */
public interface BParamMapper extends BaseMapper<BParam> {

    @Select("SELECT\n" +
            "\t* \n" +
            "FROM\n" +
            "\tpublic.b_param \n" +
            "WHERE\n" +
            "\tsatellite_id = #{satId} \n" +
            "\tAND para_name LIKE'%电源%' \n" +
            "\tOR para_name LIKE'%蓄电池组%' \n" +
            "\tOR para_name LIKE'%数传%' \n" +
            "\tOR para_name LIKE'%星下点%' \n" +
            "\tOR para_name LIKE'%定向%' \n" +
            "\tAND para_name LIKE'%阳照区%' \n" +
            "\tLIMIT 1000 OFFSET 0")
    List<BParam> queryByCondition(long satId);
}
