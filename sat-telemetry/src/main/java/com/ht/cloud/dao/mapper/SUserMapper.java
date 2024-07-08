package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.entity.SUser;
import org.apache.ibatis.annotations.Param;

import java.util.Set;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
public interface SUserMapper extends BaseMapper<SUser> {

    Set<Long> queryPushParamSet(@Param("pushKey") String pushKey);
}
