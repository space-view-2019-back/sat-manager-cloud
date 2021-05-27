package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.SPermissionBO;
import com.ht.cloud.dao.mapper.SPermissionMapper;
import com.ht.cloud.entity.SPermission;
import com.ht.cloud.service.ISPermissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
@Service
public class SPermissionServiceImpl extends ServiceImpl<SPermissionMapper, SPermission> implements ISPermissionService {

    @Autowired
    private SPermissionMapper sPermissionMapper;

    @Override
    public List<SPermissionBO> queryAllPermissionAndMenu() {
        return sPermissionMapper.queryAllPermissionAndMenu();
    }
}
