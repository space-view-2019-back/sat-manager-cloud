package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.DEnumerate;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-01-25
 */
public interface IPGDEnumerateService extends IService<DEnumerate> {
    DEnumerate getByLabel(String label);
}
