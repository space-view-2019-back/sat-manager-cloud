package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.DEnumerateMapper;
import com.ht.cloud.model.entity.DEnumerate;
import com.ht.cloud.service.IDEnumerateService;
import com.ht.cloud.utils.JacksonUtil;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2024-08-20
 */
@Service
public class DEnumerateServiceImpl extends ServiceImpl<DEnumerateMapper, DEnumerate> implements IDEnumerateService {

    @Override
    public Map<String, Long> pushEfSatelliteMap() {
        return JacksonUtil.jsonToMap(lambdaQuery().eq(DEnumerate::getLabel, "SATELLITE_LIST_8511").one().getValue(), String.class, Long.class);
    }

    @Override
    public String getValue(String labelName) {
        return this.lambdaQuery().eq(DEnumerate::getStatus, 1)
                .eq(DEnumerate::getLabel, labelName).one().getValue();
    }

}
