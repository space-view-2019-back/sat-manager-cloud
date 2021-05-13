package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.entity.RUserParam;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
public interface RUserParamMapper extends BaseMapper<RUserParam> {

	//获取所有用户订阅参数及手机号缓存
		@Select("select r_user_param.*, s_user.mobile from s_user inner join r_user_param"
				+ " on s_user.id = r_user_param.user_id  and s_user.status = 1 ORDER BY s_user.id DESC")
	List<RUserParam> queryAllUserParamList();
}
