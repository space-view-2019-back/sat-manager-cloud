package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.RUserSubscribe;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
public interface RUserSubscribeMapper extends BaseMapper<RUserSubscribe> {

    @Select("select r_user_subscribe.*, r_user_message.message from r_user_message inner join r_user_subscribe"
            +" on r_user_message.id = r_user_subscribe.message_id and r_user_subscribe.user_id = #{userId} order by r_user_subscribe.user_id desc"
    )
    List<RUserSubscribe> queryUnReadMessage(Long userId);
}
