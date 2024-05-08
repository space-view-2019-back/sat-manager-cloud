package com.ht.cloud.utils;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.model.entity.BParam;
import com.ht.cloud.model.enums.ProcIdTypeEnum;
import com.ht.cloud.service.IBParamService;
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

    public static void initParamCodeMap(Long satelliteId) {
        SpringUtil.getBean(IBParamService.class).lambdaQuery().eq(ObjectUtil.isNotNull(satelliteId), BParam::getSatelliteId, satelliteId).list().forEach(item -> {
            CacheService.putParamCache(item);
            if (ProcIdTypeEnum.DESCRIPTION.equals(item.getProcId()) && StrUtil.isNotEmpty(item.getProcDesc())) {
                ServiceUtil.util.getParamDescMap().put(item.getId(), paramInfoMap(item, item.getProcDesc()));
            }
        });
        log.info("==参数初始化完毕== ");
    }

    private static Map<Integer, String> paramInfoMap(BParam param, String proDesc) {
        Map<Integer, String> retMap = new HashMap<>();
        StrUtil.split(proDesc.replaceAll(StrUtil.SPACE, StrUtil.EMPTY), "|").forEach(item -> {
            String[] itemInfo = item.split("-");
            if (itemInfo.length == 2) {
                try {
                    retMap.put(Integer.valueOf(itemInfo[0]), itemInfo[1]);
                } catch (Exception e) {
                    log.error("{}#{} 错误描述值{}", param.getParaCode(), param.getSatelliteId(), item);
                }
            }
        });
        return retMap;
    }

}
