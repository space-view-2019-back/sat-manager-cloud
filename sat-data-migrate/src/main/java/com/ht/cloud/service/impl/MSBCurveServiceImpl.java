package com.ht.cloud.service.impl;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.entity.MSBCurve;
import com.ht.cloud.dao.mapper.MSBCurveMapper;
import com.ht.cloud.service.IMSBCurveService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-06-16
 */
@Service
@DS("sqlserver")
public class MSBCurveServiceImpl extends ServiceImpl<MSBCurveMapper, MSBCurve> implements IMSBCurveService {

}
