package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.bo.RUserSubscribeBO;
import com.ht.cloud.entity.RUserSubscribe;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
public interface RUserSubscribeMapper extends BaseMapper<RUserSubscribe> {

    @Select("SELECT\n" +
            "\tr_user_subscribe.*,\n" +
            "\tr_user_message.message \n" +
            "FROM\n" +
            "\tr_user_message\n" +
            "\tINNER JOIN r_user_subscribe ON r_user_message.ID = r_user_subscribe.message_id \n" +
            "\tAND r_user_subscribe.user_id = #{userId} \n" +
            "\tAND r_user_subscribe.read_time IS NULL \n" +
            "ORDER BY\n" +
            "\tr_user_subscribe.user_id DESC")
    List<RUserSubscribeBO> queryUnReadMessage(Long userId);
}
