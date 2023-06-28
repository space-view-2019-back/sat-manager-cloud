package com.ht.cloud.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.AitDataSourceProperty;
import com.ht.cloud.config.DbErrorException;
import com.ht.cloud.entity.GSatelite;
import com.ht.cloud.entity.GStyle;
import com.ht.cloud.dao.mapper.GStyleMapper;
import com.ht.cloud.service.IGStyleService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.utils.ServiceUtil;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 卫星型号，型号下包括批次，也可以直接包含卫星。 服务实现类
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
@Service
public class GStyleServiceImpl extends ServiceImpl<GStyleMapper, GStyle> implements IGStyleService {

    @Override
    public void initDataSource(Long styleUID) {
        GStyle style =  getById(styleUID);
        if(ObjectUtil.isNull(style)){
            throw new DbErrorException("基础库型号ID错误");
        }
        AitDataSourceProperty dataSourceProperty =   style.transDataSource();
        ServiceUtil.instance.addDataBases(dataSourceProperty);
        ServiceUtil.threadLocal.set(dataSourceProperty.getLockKey());
    }
}
