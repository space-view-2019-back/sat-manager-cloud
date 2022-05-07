package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BTaskDataMapper;
import com.ht.cloud.entity.BTaskData;
import com.ht.cloud.service.IBTaskDataService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-03-22
 */
@Service
public class BTaskDataServiceImpl extends ServiceImpl<BTaskDataMapper, BTaskData> implements IBTaskDataService {

    @Autowired
    private BTaskDataMapper taskDataMapper;

    @Override
    public IPage<BTaskData> listPaging(Page<BTaskData> page, LambdaQueryWrapper<BTaskData> wrapper) {
        return this.taskDataMapper.listPaging(page, wrapper);
    }
}
