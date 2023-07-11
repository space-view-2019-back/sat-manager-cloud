package com.ht.cloud.service;

import com.ht.cloud.entity.DEnumerate;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wang
 * @since 2022-12-23
 */
public interface IDEnumerateService extends IService<DEnumerate> {
    DEnumerate getByLabel(String labelName);
}
