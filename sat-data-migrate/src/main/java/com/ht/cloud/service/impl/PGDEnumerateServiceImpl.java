package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.PGDEnumerateMapper;
import com.ht.cloud.model.entity.DEnumerate;
import com.ht.cloud.service.IPGDEnumerateService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-01-25
 */
@Service
public class PGDEnumerateServiceImpl extends ServiceImpl<PGDEnumerateMapper, DEnumerate> implements IPGDEnumerateService {
    @Override
    public DEnumerate getByLabel(String label) {
        List<DEnumerate> list = this.lambdaQuery()
                .eq(DEnumerate::getLabel, label)
                .eq(DEnumerate::getStatus, 1)
                .list();
        if (CollectionUtil.isEmpty(list)) {
            return null;
        }
        return list.get(0);
    }
}
