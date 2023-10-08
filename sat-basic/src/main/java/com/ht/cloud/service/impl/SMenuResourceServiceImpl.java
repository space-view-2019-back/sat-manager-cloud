package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.SMenuResourceMapper;
import com.ht.cloud.model.dto.user.FixResourceCodeDto;
import com.ht.cloud.model.entity.SMenuResource;
import com.ht.cloud.service.ISMenuResourceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2022-06-06
 */
@Service
public class SMenuResourceServiceImpl extends ServiceImpl<SMenuResourceMapper, SMenuResource> implements ISMenuResourceService {

    @Autowired
    private SMenuResourceMapper menuResourceMapper;

    @Override
    public List<String> getAssignResourceByRole(List<Long> roleIds, List<Long> satIds) {
        return menuResourceMapper.getAssignResourceByRoleSatellite(roleIds, satIds);
    }

    @Override
    public Set<String> getAssignInfoByUserId(Long userId) {
        return menuResourceMapper.getAssignResourceByUser(userId);
    }

    @Override
    public List<Long> getResourceId(List<String> codeList) {
        return menuResourceMapper.getResourceId(codeList);
    }


    @Override
    public List<FixResourceCodeDto> getFixResourceCodeList() {
        return menuResourceMapper.getFixResourceCodeList();
    }

    @Override
    public void updateResourceCode(List<FixResourceCodeDto> resourceCodeDtoList) {
        menuResourceMapper.updateResourceCode(resourceCodeDtoList);
    }

}
