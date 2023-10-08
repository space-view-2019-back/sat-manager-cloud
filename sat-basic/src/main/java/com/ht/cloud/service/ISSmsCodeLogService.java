package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.SSmsCodeLog;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2023-01-20
 */
public interface ISSmsCodeLogService extends IService<SSmsCodeLog> {
    void saveLog(String mobile, String randomCode, Integer type,Integer exTime);
}
