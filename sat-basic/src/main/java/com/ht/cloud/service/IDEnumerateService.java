package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.DEnumerate;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2021-10-19
 */
public interface IDEnumerateService extends IService<DEnumerate> {
    String getValue(String labelName);
}
