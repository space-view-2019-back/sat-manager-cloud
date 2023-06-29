package com.ht.cloud.service;

import com.ht.cloud.bo.AitDataSourceProperty;
import com.ht.cloud.entity.GStyle;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 * 卫星型号，型号下包括批次，也可以直接包含卫星。 服务类
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
public interface IGStyleService extends IService<GStyle> {

    void initDataSource(Long styleUID);

}
