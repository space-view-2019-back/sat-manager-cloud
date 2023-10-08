package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.dao.mapper.DEnumerateMapper;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.entity.DEnumerate;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-22
 */
@Service
public class DEnumerateServiceImpl extends ServiceImpl<DEnumerateMapper, DEnumerate> implements IDEnumerateService {

    @Override
    public DEnumerate getByLabel(String labelName) {
        List<DEnumerate> list = this.lambdaQuery()
                .eq(DEnumerate::getLabel, labelName)
                .eq(DEnumerate::getStatus, 1)
                .list();
        if (CollectionUtil.isEmpty(list)) {
            return null;
        }
        return list.get(0);
    }

    @Override
    public List<BSatellite> getSatelliteList() {
        return JacksonUtil.parseObject(getByLabel("SatelliteList").getValue(), new TypeReference<List<BSatellite>>() {
        });
    }

    @Override
    public Map<Long, BSatellite> getSatelliteMap() {
        return getSatelliteList().stream().collect(Collectors.toMap(item->item.getId(), sat->sat));
    }

    @Override
    public String getValue(String labelName) {
        return getByLabel(labelName).getValue();
    }

}
