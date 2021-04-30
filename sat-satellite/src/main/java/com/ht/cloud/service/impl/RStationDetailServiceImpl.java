package com.ht.cloud.service.impl;

import com.ht.cloud.bo.RStationDetailBO;
import com.ht.cloud.entity.RStationDetail;
import com.ht.cloud.dao.mapper.RStationDetailMapper;
import com.ht.cloud.service.IRStationDetailService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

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

    @Override
    public List<RStationDetailBO> selectStationBySatIdAndFunction(Long satelliteId, String function) {
        return stationDetailMapper.selectStationBySatIdAndFunction(satelliteId,function);
    }
}
