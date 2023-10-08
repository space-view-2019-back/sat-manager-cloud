package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.BSatellite;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-22
 */
public interface IBSatelliteService extends IService<BSatellite> {
    List<BSatellite> queryAll();
}
