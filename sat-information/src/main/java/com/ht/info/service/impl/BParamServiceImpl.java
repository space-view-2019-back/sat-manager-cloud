package com.ht.info.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.utils.StrUtil;
import com.ht.info.dao.mapper.BParamMapper;
import com.ht.info.service.IBParamService;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
@Service
public class BParamServiceImpl extends ServiceImpl<BParamMapper, BParam> implements IBParamService {

    @Override
    public List<BParam> listParamByCondition(BParam param) {
        LambdaQueryWrapper<BParam> lambdaQuery = Wrappers.lambdaQuery(BParam.class);
        String id = param.getId();
        String paraCode = param.getParaCode();
        String paraCodeType = param.getParaCodeType();
        String paraName = param.getParaName();
        Integer satelliteId = param.getSatelliteId();

        lambdaQuery.eq(StrUtil.isNotBlank(id), BParam::getId, id)
                .likeRight(StrUtil.isNotBlank(paraCode), BParam::getParaCode, paraCode)
                .likeRight(StrUtil.isNotBlank(paraCodeType), BParam::getParaCode, paraCodeType)
                .like(StrUtil.isNotBlank(paraName), BParam::getParaName, paraName)
                .eq(satelliteId != null, BParam::getSatelliteId, satelliteId)
                .orderByAsc(BParam::getParaCode);
        return this.list(lambdaQuery);
    }
}
