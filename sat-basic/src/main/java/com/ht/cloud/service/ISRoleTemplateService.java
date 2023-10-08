package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.dto.role.QueryRoleDTO;
import com.ht.cloud.model.entity.SRoleTemplate;

import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
public interface ISRoleTemplateService extends IService<SRoleTemplate> {

    Page<SRoleTemplate> listPage(QueryRoleDTO query);

    List<Long> getRoleIds(String roleName);
}
