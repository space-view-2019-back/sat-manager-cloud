package com.ht.cloud.service;

import com.ht.cloud.entity.BFrameData;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-01-13
 */
public interface ITDBFrameDataService {

    /**
     * 单条数据插入
     *
     * @param frameData 插入的数据
     */
    void save(BFrameData frameData);

    /**
     * 参数表分区
     */
    void partition();

    /**
     * 创建超级表
     */
    void createSTable();
}
