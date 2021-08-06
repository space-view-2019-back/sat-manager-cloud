package com.ht.cloud.service.impl;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BUrgentTaskMapper;
import com.ht.cloud.entity.BUrgentTask;
import com.ht.cloud.service.IBUrgentTaskService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-20
 */
@Service
@DS("qxsj-dp")
public class BUrgentTaskServiceImpl extends ServiceImpl<BUrgentTaskMapper, BUrgentTask> implements IBUrgentTaskService {

    @Autowired
    private BUrgentTaskMapper urgentTaskMapper;

    @Override
    public void saveUrgentTask(BUrgentTask bUrgentTask) {
        urgentTaskMapper.saveUrgentTask(bUrgentTask);
    }
}
