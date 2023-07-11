package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.constant.AitGlobalConstant;
import com.ht.cloud.entity.GStyle;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 * 卫星型号，型号下包括批次，也可以直接包含卫星。 Mapper 接口
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
@DS(AitGlobalConstant.SQL_SERVER_GLOBAL)
public interface GStyleMapper extends BaseMapper<GStyle> {

}
