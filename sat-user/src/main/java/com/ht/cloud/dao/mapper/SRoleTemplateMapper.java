package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.dto.role.QueryRoleDTO;
import com.ht.cloud.entity.SRoleTemplate;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface SRoleTemplateMapper extends BaseMapper<SRoleTemplate> {
    
    Page<SRoleTemplate> listPage(QueryRoleDTO query);
    
}
