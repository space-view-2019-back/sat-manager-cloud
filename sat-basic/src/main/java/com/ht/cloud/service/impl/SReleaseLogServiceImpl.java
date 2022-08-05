package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ht.cloud.dto.release.QueryReleaseLogDTO;
import com.ht.cloud.entity.SReleaseLog;
import com.ht.cloud.dao.mapper.SReleaseLogMapper;
import com.ht.cloud.service.ISReleaseLogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-08-01
 */
@Service
public class SReleaseLogServiceImpl extends ServiceImpl<SReleaseLogMapper, SReleaseLog> implements ISReleaseLogService {

    @Autowired
    private SReleaseLogMapper releaseLogMapper;

    @Override
    public Page<SReleaseLog> listPage(QueryReleaseLogDTO dto) {
        return releaseLogMapper.listPage(dto);
    }
}
