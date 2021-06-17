package com.ht.cloud.service.impl;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.entity.PGBCurvePoint;
import com.ht.cloud.dao.mapper.PGBCurvePointMapper;
import com.ht.cloud.service.IPGBCurvePointService;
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
@DS("postgresql")
public class PGBCurvePointServiceImpl extends ServiceImpl<PGBCurvePointMapper, PGBCurvePoint> implements IPGBCurvePointService {

}
