package com.ht.cloud.dao.mapper;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.entity.SUser;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */

@DS("#ait-ds")
public interface SUserMapper extends BaseMapper<SUser> {

}
