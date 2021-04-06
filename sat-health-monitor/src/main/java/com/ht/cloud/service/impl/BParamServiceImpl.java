package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BParamMapper;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.service.IBParamService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
@Service
public class BParamServiceImpl extends ServiceImpl<BParamMapper, BParam> implements IBParamService {

    @Autowired
    private BParamMapper bParamMapper;
    @Override
    public List<BParam> selectById(Long id) {
        List<BParam> paramList = bParamMapper.selectBySatelliteId(id);
        return paramList;
    }
}
