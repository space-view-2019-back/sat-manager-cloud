package com.ht.cloud.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BPackage;
import com.ht.cloud.entity.BParam;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-07-01
 */
public interface IBPackageService extends IService<BPackage> {

	/**
	 * key-satelliteId，value- [key为遥测包的pkgFlag，value为对应包类型参数list<BParam>的Map
	 * 如无缓存，走DB并添加缓存
	 * 
	 * @return
	 */
	Map<Integer, Map<String, List<BParam>>> getMapEntityByCache();

}
