package com.ht.cloud.utils;

import com.ht.cloud.model.entity.BParam;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;

import java.util.HashMap;
import java.util.Map;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-25
 */
@Slf4j
@Order(2)
public class CacheService extends CacheUtil {

    /* ++++++++++++++++++++++++++++++++++BSatellite相关缓存++++++++++++++++++++++++++++++++++ */
    /**
     * 参数对象缓存
     */
    private static Map<String, BParam> paramCache = new HashMap<>();

    public static void putParamCache(BParam param) {
        paramCache.put(param.getId().toString(), param);
        paramCache.put(param.getParaCode() + "_" + param.getSatelliteId(), param);
    }

    public static BParam getParamCache(String paramKey) {
        return paramCache.get(paramKey);
    }

}
