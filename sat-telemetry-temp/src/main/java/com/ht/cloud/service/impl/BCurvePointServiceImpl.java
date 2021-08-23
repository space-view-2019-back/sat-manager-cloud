package com.ht.cloud.service.impl;

import org.springframework.stereotype.Service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BCurvePointMapper;
import com.ht.cloud.entity.BCurvePoint;
import com.ht.cloud.service.IBCurvePointService;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-25
 */
@Service
public class BCurvePointServiceImpl extends ServiceImpl<BCurvePointMapper, BCurvePoint> implements IBCurvePointService {

}
