package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BSatelliteMapper;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.utils.CollectionUtil;
import com.ht.cloud.utils.HexUtil;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-22
 */
@Service
public class BSatelliteServiceImpl extends ServiceImpl<BSatelliteMapper, BSatellite> implements IBSatelliteService {

    @Autowired
    private BSatelliteMapper satelliteMapper;

    @Autowired
    private IDEnumerateService enumerateService;

    @Override
    public List<BSatellite> queryAll() {
        return this.list();
    }

    @Override
    public Map<Long, String> pushHySatelliteMap() {
        List<BSatellite> satelliteList = satelliteMapper.pushHySatelliteMap();
        if (CollectionUtil.isEmpty(satelliteList)) {
            return new HashMap<>();
        }
        satelliteList.forEach(item -> {
            item.setCatalogNumber(HexUtil.toFixedLengthHexString(Long.valueOf(item.getCatalogNumber()), 6));
        });
        return satelliteList.stream().collect(Collectors.toMap(BSatellite::getId, BSatellite::getCatalogNumber));
    }

    @Override
    public Map<Long, String> pushEfSatelliteMap() {
        Map<String, Long> sateCfgMap = JacksonUtil.jsonToMap(enumerateService.getByLabel("SATELLITE_LIST_8511").getValue(), String.class, Long.class);
        Map<Long, String> retMap = new HashMap<>();
        sateCfgMap.forEach((catalogNumber, sateId) -> {
            retMap.put(sateId, catalogNumber);
        });
        return retMap;
    }
}
