package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.entity.BParam;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.vo.SelectVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wang
 * @since 2022-11-22
 */
@DS("#ait-ds")
public interface BParamMapper extends BaseMapper<BParam> {

}
