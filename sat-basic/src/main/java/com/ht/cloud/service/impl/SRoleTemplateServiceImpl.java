package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SRoleTemplateMapper;
import com.ht.cloud.model.dto.role.QueryRoleDTO;
import com.ht.cloud.model.entity.SRoleTemplate;
import com.ht.cloud.service.ISRoleTemplateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
@Service
public class SRoleTemplateServiceImpl extends ServiceImpl<SRoleTemplateMapper, SRoleTemplate> implements ISRoleTemplateService {

    @Autowired
    private SRoleTemplateMapper roleTemplateMapper;

    @Override
    public Page<SRoleTemplate> listPage(QueryRoleDTO query) {
        return roleTemplateMapper.listPage(query);
    }

    @Override
    public List<Long> getRoleIds(String roleName) {
        return roleTemplateMapper.getRoleIds(roleName);
    }

}
