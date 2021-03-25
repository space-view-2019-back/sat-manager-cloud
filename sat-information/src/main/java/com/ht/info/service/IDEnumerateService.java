package com.ht.info.service;

import java.util.List;
import java.util.Map;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.DEnumerate;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-15
 */
public interface IDEnumerateService extends IService<DEnumerate> {

	 /**
     * 根据label，查询一条记录
     */
    DEnumerate getOneByLabel(String label);
    /**
           * 枚举d_enumerate表缓存信息，如无缓存，走DB并添加缓存
     * @return
     */
    Map<String, DEnumerate> getMapEntityByCache();
}
