package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BParamMapper;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.service.IBParamService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ht.cloud.utils.*;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-03-19
 */
@Service
public class BParamServiceImpl extends ServiceImpl<BParamMapper, BParam> implements IBParamService {

    @Autowired
    private BParamMapper bParamMapper;
    @Autowired
    private IBParamService ibParamService;

    /**
     * 根据卫星id获取所有的参数
     *
     * @param param 参数信息
     * @return 参数list
     */
    @Override
    public List<BParam> listParamByCondition(BParam param) {
        LambdaQueryWrapper<BParam> lambdaQuery = Wrappers.lambdaQuery(BParam.class);
        Long id = param.getId();
        String paraCode = param.getParaCode();
        String paraName = param.getParaName();
        Long satelliteId = param.getSatelliteId();

        lambdaQuery.eq(null != id, BParam::getId, id)
                .likeRight(StrUtil.isNotBlank(paraCode), BParam::getParaCode, paraCode)
                .like(StrUtil.isNotBlank(paraName), BParam::getParaName, paraName)
                .eq(null != satelliteId, BParam::getSatelliteId, satelliteId)
                .orderByAsc(BParam::getParaCode);
        return this.list(lambdaQuery);
    }
}
