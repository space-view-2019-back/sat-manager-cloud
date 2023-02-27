package com.ht.cloud.service;

import com.ht.cloud.entity.BFrameData;

import java.time.LocalDateTime;
import java.util.List;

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
     * 批量数据插入
     *
     * @param frameDataList 插入的数据
     */
    void saveBatch(List<BFrameData> frameDataList) throws Exception;

    /**
     * 遥测帧表分区
     */
    void partition(List<Long> satelliteIdList);

    /**
     * 遥测帧表分区
     */
    void partition();

    /**
     * 创建超级表
     */
    void createSTable();

    /**
     * 清除分区
     */
    void dropTable(Long satelliteId);

}
