package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.SMenu;
import com.ht.cloud.model.vo.MenuVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface SMenuMapper extends BaseMapper<SMenu> {


    @Select("SELECT"
            + "    sm.* "
            + "FROM"
            + "    s_menu sm "
            + "WHERE"
            + "    sm.ID IN ("
            + "    SELECT"
            + "        smr.menu_id "
            + "    FROM"
            + "        s_menu_resource smr "
            + "    WHERE"
            + "        smr.ID IN ("
            + "        SELECT"
            + "            rrr.resource_id "
            + "        FROM"
            + "            r_role_resource rrr "
            + "        WHERE"
            + "            rrr.role_id IN ( SELECT rur.role_id FROM r_user_role rur WHERE rur.user_id = #{userId} ) "
            + "        ) "
            + "    )")
    List<MenuVO> getAuthMenuList(@Param("userId") Long userId);

}
