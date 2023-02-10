package com.ht.cloud.service;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BTle;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-09-02
 */
public interface IBTleService extends IService<BTle> {
    /**
     * 获取离给定时间最近的两行数
     *
     * @param satelliteId 卫星id
     * @param time        给定时间
     */
    BTle getLatest(Long satelliteId, LocalDateTime time);
}
