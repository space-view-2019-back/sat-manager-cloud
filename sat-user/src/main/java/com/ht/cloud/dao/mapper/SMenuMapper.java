package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.SMenu;
import com.ht.cloud.vo.SelectVo;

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

    @Select("SELECT DISTINCT ON" +
            "  ( menu.ID ) menu.ID," +
            "  menu.*," +
            "  sUser.ID userId " +
            "FROM" +
            "  s_menu menu," +
            "  s_permission permission," +
            "  r_role_permission rolePermission," +
            "  r_user_role userRole," +
            "  s_user sUser " +
            "WHERE" +
            "  sUser.ID = #{userId} " +
            "  AND userRole.user_id = sUser.ID " +
            "  AND rolePermission.role_id = userRole.role_id " +
            "  AND rolePermission.status = TRUE " +
            "  AND rolePermission.permission_id = permission.ID " +
            "  AND permission.required_permission = TRUE " +
            "  AND permission.menu_id = menu.ID")
    List<SMenu> getMenuByUserId(Long userId);
    
}
