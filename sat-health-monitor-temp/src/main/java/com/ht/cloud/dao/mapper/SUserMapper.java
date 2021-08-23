package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.SUser;
import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
@DS("pgtest")
public interface SUserMapper extends BaseMapper<SUser> {

}
