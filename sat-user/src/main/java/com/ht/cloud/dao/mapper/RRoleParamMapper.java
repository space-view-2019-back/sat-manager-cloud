package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.RRoleParam;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-12
 */
public interface RRoleParamMapper extends BaseMapper<RRoleParam> {

    @Select("SELECT\n" +
            "\trrp .param_id\n" +
            "FROM\n" +
            "\t\"r_role_param\" rrp,\t\n" +
            "\tr_user_role rur,\n" +
            "\ts_user su\n" +
            "\twhere rrp.role_id = rur.role_id\n" +
            "\tand rur.user_id = su.id\n" +
            "\tand su.id = #{userId}")
    List<Long> queryUserParam(Long userId);
}
