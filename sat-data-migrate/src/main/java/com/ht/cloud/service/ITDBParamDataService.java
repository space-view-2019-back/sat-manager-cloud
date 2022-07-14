package com.ht.cloud.service;

import com.ht.cloud.entity.BParamData;

import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-01-13
 */
public interface ITDBParamDataService {
    /**
     * 批量插入
     *
     * @param paramDataList 批量插入的数据
     */
    void saveBatch(List<BParamData> paramDataList) throws Exception;

    /**
     * 参数表分区
     */
    void partition();

    /**
     * 创建超级表
     */
    void createSTable();
}
