package com.ht.cloud.service.impl;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BStationMapper;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.vo.StationDetailInfoVo;

import cn.hutool.core.util.ObjectUtil;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-03-26
 */
@Service
public class BStationServiceImpl extends ServiceImpl<BStationMapper, BStation> implements IBStationService {

	@Autowired
	private BStationMapper stationMapper;
	
	private Map<Long,BStation> staMap =  Collections.synchronizedMap(new HashMap<>());

	/**
	 * 获取地面站支持的功能
	 */
	@Override
	public List<StationDetailInfoVo> getStationDetailInfo(Long stationId) {
		return stationMapper.getStationDetailInfo(stationId);
	}
	
    @Override
	public BStation getStation(Long id) {
        BStation ety = staMap.get(id) ;
        if(ObjectUtil.isEmpty(ety)) {
            ety = getById(id);
            staMap.put(id, ety);
            return ety;
        }
        return ety;
    }
}
