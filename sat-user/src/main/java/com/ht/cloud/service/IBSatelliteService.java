package com.ht.cloud.service;

import com.ht.cloud.entity.BSatellite;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
public interface IBSatelliteService extends IService<BSatellite> {

    List<BSatellite> getAssignSatByRoleId(List<Long> roleIds);

}
