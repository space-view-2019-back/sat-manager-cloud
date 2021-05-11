package com.ht.cloud.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.RUserParam;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author LJH
 * @since 2021-04-13
 */
public interface IRUserParamService extends IService<RUserParam> {
	
	/**
	 * 缓存用户订阅参数及手机号
	 */
	void initUserParamCache();
	
	/**
	 * 查询所有用户订阅参数及手机号
	 * @return
	 */
	List<RUserParam> queryAllUserParamList();
	
}
