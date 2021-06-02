package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RStationDetailMapper;
import com.ht.cloud.entity.RStationDetail;
import com.ht.cloud.service.IRStationDetailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author LJH
 * @since 2021-04-30
 */
@Service
public class RStationDetailServiceImpl extends ServiceImpl<RStationDetailMapper, RStationDetail> implements IRStationDetailService {

    @Autowired
    RStationDetailMapper stationDetailMapper;


}
