package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.bo.RRolePermissionBO;
import com.ht.cloud.entity.RRolePermission;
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
public interface RRolePermissionMapper extends BaseMapper<RRolePermission> {

    @Select("SELECT\n" +
            "\tsrp.*,\n" +
            "\tsp.permission_code AS permissionCode,\n" +
            "\tsp.permission_name AS permissionName,\n" +
            "\tsr.role_name AS roleName \n" +
            "FROM\n" +
            "\ts_role sr,\n" +
            "\ts_permission sp,\n" +
            "\tr_role_permission srp \n" +
            "WHERE\n" +
            "\tsr.ID = srp.role_id \n" +
            "\tAND sp.\"id\" = srp.permission_id \n" +
            "\tAND srp.status = TRUE\n" +
            "\tORDER BY srp.\"id\" ,sr.id")
    List<RRolePermissionBO> queryRolePermisison();
}
