package com.ht.cloud.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BSatelliteMapper;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.service.IBSatelliteService;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
@Service
public class BSatelliteServiceImpl extends ServiceImpl<BSatelliteMapper, BSatellite> implements IBSatelliteService {

    private Map<Long, BSatellite> satMap = Collections.synchronizedMap(new HashMap<>());

    @Override
    public BSatellite getSatellite(Long id) {
        if (ObjectUtil.isEmpty(id)) {
            return null;
        }
        BSatellite ety = satMap.get(id);
        if (ObjectUtil.isEmpty(ety)) {
            ety = getById(id);
            satMap.put(id, ety);
            return ety;
        }
        return ety;
    }

}
