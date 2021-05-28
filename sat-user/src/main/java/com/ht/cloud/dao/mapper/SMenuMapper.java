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

    @Select("     SELECT distinct\n" +
            "            sm.*,\n" +
            "            su.id\n" +
            "        FROM\n" +
            "            r_user_role sur,\n" +
            "            s_role sr,\n" +
            "            r_role_permission srp,\n" +
            "            s_permission sp,\n" +
            "            s_menu sm,\n" +
            "            s_user su\n" +
            "        WHERE\n" +
            "            sm.\"id\" = sp.menu_id\n" +
            "          and sp.\"id\" = srp.permission_id\n" +
            "          and srp.role_id = sr.\"id\"\n" +
            "          and sr.\"id\" = sur.role_id\n" +
            "          and sur.user_id = su.id\n" +
            "          and su.id = #{userId}")
    List<SMenu> getMenuByUserId(Long userId);
}
