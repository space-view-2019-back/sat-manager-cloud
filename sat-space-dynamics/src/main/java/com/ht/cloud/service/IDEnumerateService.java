package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.DEnumerate;

import java.util.Map;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author wh
 * @since 2024-08-20
 */
public interface IDEnumerateService extends IService<DEnumerate> {

    Map<String, Long> pushEfSatelliteMap();

    String getValue(String labelName);
}
