package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.constant.AitGlobalConstant;
import com.ht.cloud.entity.GSatelite;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.vo.SelectVO;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
@DS(AitGlobalConstant.SQL_SERVER_GLOBAL)
public interface GSateliteMapper extends BaseMapper<GSatelite> {

    List<SelectVO> getStyleBatchSateliteList();

}
