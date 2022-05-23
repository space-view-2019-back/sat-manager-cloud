package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.DEnumerate;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-05-20
 */
public interface IDEnumerateService extends IService<DEnumerate> {
    DEnumerate getByLabel(String label);
}
