package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.dao.mapper.DCustomizedEnumerate23Mapper;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.entity.DCustomizedEnumerate23;
import com.ht.cloud.service.IDCustomizedEnumerate23Service;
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
 * @since 2021-07-20
 */
@Service
public class DCustomizedEnumerate23ServiceImpl extends ServiceImpl<DCustomizedEnumerate23Mapper, DCustomizedEnumerate23> implements IDCustomizedEnumerate23Service {

    @Override
    public String getValue(String labelName) {
        return this.lambdaQuery().eq(DCustomizedEnumerate23::getStatus, 1)
                .eq(DCustomizedEnumerate23::getLabel, labelName).one().getValue();
    }



}
