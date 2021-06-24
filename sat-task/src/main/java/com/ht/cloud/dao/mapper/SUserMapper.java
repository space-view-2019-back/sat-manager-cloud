package com.ht.cloud.dao.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.ht.cloud.entity.SUser;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
public interface SUserMapper extends BaseMapper<SUser> {
	
    @Select("select 1 from s_user ${ew.customSqlSegment}")
    Integer isExist(@Param(Constants.WRAPPER) Wrapper<SUser> wrapper);
    
    List<SUser> getUserByRoleId(@Param("roleId") Long roleId);

}
