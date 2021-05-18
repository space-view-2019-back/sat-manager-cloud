package com.ht.cloud.service.impl;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BStationMapper;
import com.ht.cloud.entity.BStation;
import com.ht.cloud.service.IBStationService;
import com.ht.cloud.vo.StationDetailInfoVo;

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
	

	/**
	 * 获取地面站支持的功能
	 */
	@Override
	public List<StationDetailInfoVo> getStationDetailInfo(Long stationId) {
		return stationMapper.getStationDetailInfo(stationId);
		
	}
}
