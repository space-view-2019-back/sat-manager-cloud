package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.bo.RUserSubscribeBO;
import com.ht.cloud.entity.RUserSubscribeMessage;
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
public interface RUserSubscribeMessageMapper extends BaseMapper<RUserSubscribeMessage> {

    @Select("SELECT \n" +
            "r_user_subscribe_message.*, \n" +
            "r_user_message.* \n" +
            "FROM r_user_message INNER JOIN r_user_subscribe_message ON r_user_message.ID = r_user_subscribe_message.message_id \n" +
            "AND r_user_subscribe_message.user_id = #{userId}\n" +
            "AND r_user_subscribe_message.read_time IS NULL \n" +
            "ORDER BY\n" +
            "\tr_user_subscribe_message.user_id DESC")
    IPage<RUserSubscribeBO> queryUnReadMessage(Page<RUserSubscribeBO> page, Long userId);

    @Select("SELECT * from r_user_subscribe_message where user_id = #{userId} and read_time is null ")
    List<RUserSubscribeMessage> queryUserUnreadMessage(Long userId);
}
