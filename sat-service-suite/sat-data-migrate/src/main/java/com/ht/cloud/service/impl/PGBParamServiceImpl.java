package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.PGBParamMapper;
import com.ht.cloud.model.entity.BParam;
import com.ht.cloud.service.IPGBParamService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-06-16
 */
@Service
public class PGBParamServiceImpl extends ServiceImpl<PGBParamMapper, BParam> implements IPGBParamService {

    @Autowired
    private PGBParamMapper pgbParamMapper;

    @Override
    public void dropRoleParam(Long satelliteId) {
        pgbParamMapper.dropRoleParam(satelliteId);
    }

    @Override
    public void dropUserParam(Long satelliteId) {
        pgbParamMapper.dropUserParam(satelliteId);
    }
}
