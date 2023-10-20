package com.ht.cloud.service;

import com.ht.cloud.model.entity.BPackageData;

import java.util.List;
import java.util.Set;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2023-08-15
 */
public interface ITDBPackageDataService {

    /**
     * 批量插入
     *
     * @param packageDataList 批量插入的数据
     */
    void saveBatch(List<BPackageData> packageDataList) throws Exception;

    /**
     * 创建超级表
     */
    void createSTable();

    /**
     * 遥测包表分区
     */
    void partition(Set<Long> packageIds);

    /**
     * 创建表索引
     */
    void createIndex();

    /**
     * 删除子分区
     */
    void dropTables(Long packageId);
}
