package com.ht.cloud.service;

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
     * 执行批量保存操作，将指定的SQL语句执行入库操作。
     *
     * @param sql 要执行的SQL语句，用于批量保存数据
     * @throws Exception 如果执行过程中发生异常，则抛出Exception异常
     */
    void saveBatch(String sql) throws Exception;

    /**
     * 创建TDengine数据库的超级表。
     */
    void createSTable();

    /**
     * 为指定的包ID集合创建分区表。
     *
     * @param packageIds 要创建分区表的包ID集合
     */
    void partition(Set<Long> packageIds);

    /**
     * 创建数据库索引。
     */
    void createIndex();

    /**
     * 删除指定包ID的所有分区表。
     *
     * @param packageId 要删除分区表的包ID
     */
    void dropTables(Long packageId);

    long count(Long satelliteId);
}
