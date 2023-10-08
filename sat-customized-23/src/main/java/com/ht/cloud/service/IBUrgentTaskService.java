package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.BUrgentTask;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-20
 */
public interface IBUrgentTaskService extends IService<BUrgentTask> {

    void saveUrgentTask(BUrgentTask bUrgentTask);
}
