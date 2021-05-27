package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.bo.SPermissionBO;
import com.ht.cloud.entity.SPermission;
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
public interface SPermissionMapper extends BaseMapper<SPermission> {

    @Select("SELECT\n" +
            "\ts_permission.*,\n" +
            "\ts_menu.parent_id,\n" +
            "\ts_menu.\"name\" as menu_name,\n" +
            "\ts_menu.status,\n" +
            "\ts_menu.url,\n" +
            "\ts_menu.sort \n" +
            "FROM\n" +
            "\t\"s_menu\",\n" +
            "\ts_permission \n" +
            "WHERE\n" +
            "\ts_menu.\"id\" = s_permission.menu_id")
    List<SPermissionBO> queryAllPermissionAndMenu();
}
