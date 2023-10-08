package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.model.dto.role.QueryRoleDTO;
import com.ht.cloud.model.entity.SRoleTemplate;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface SRoleTemplateMapper extends BaseMapper<SRoleTemplate> {

    Page<SRoleTemplate> listPage(@Param("query") QueryRoleDTO query);

    List<Long> getRoleIds(@Param("roleName") String roleName);
}
