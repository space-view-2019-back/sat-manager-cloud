package com.ht.cloud.dao.mapper;

import com.ht.cloud.bo.MenuBO;
import com.ht.cloud.entity.SMenu;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface SMenuMapper extends BaseMapper<SMenu> {

    @Select("SELECT\n" +
            "sm.*,\n" +
            "su.\"id\" AS userId\n" +
            "FROM\n" +
            "s_menu sm,\n" +
            "s_permission sp,\n" +
            "r_role_permission rrp,\n" +
            "s_role sr,\n" +
            "r_user_role rur,\n" +
            "s_user su\n" +
            "WHERE\n" +
            "sm.ID = sp.menu_id\n" +
            "AND sp.\"id\" = rrp.permission_id\n" +
            "AND sp.required_permission = TRUE\n" +
            "AND rrp.role_id = sr.id\n" +
            "AND sr.\"id\" = rur.role_id\n" +
            "AND rur.user_id = su.ID\n" +
            "AND su.ID = #{userId}")
    List<SMenu> getMenuByUserId(Long userId);
}
