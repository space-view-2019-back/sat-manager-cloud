package com.ht.cloud.service;

import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BPackageData;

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
public interface ITDBPackageDataService {

    /**
     * 批量插入
     *
     * @param packageDataList 批量插入的数据
     */
    void saveBatch(List<BPackageData> packageDataList) throws Exception;

    /**
     * 参数表分区
     */
    void partition();

    /**
     * 创建超级表
     */
    void createSTable();

    /**
     * 遥测包表分区
     */
    void partition(List<BPackage> packages);

    /**
     * 删除子分区
     */
    void dropTable(Long satelliteId, Long packageId);

}
