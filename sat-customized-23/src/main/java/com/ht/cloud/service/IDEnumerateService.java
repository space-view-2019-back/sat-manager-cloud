package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.DEnumerate;

import java.util.List;
import java.util.Map;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-22
 */
public interface IDEnumerateService extends IService<DEnumerate> {

    DEnumerate getByLabel(String labelName);

    List<BSatellite> getSatelliteList();

    Map<Long,BSatellite> getSatelliteMap();

    String getValue(String labelName);

}
