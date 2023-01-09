package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BTle;

import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-08-04
 */
public interface IBTleService extends IService<BTle> {

    List<Long> getLastTle(List<Long> satelliteId);
}
