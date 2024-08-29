package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BVoyageDataMapper;
import com.ht.cloud.model.dto.ship.QueryAreaShipDto;
import com.ht.cloud.model.entity.BVoyageData;
import com.ht.cloud.model.vo.ship.ShipInfoVo;
import com.ht.cloud.model.vo.ship.ShipPointVo;
import com.ht.cloud.service.IBVoyageDataService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2024-08-08
 */
@Service
public class BVoyageDataServiceImpl extends ServiceImpl<BVoyageDataMapper, BVoyageData> implements IBVoyageDataService {

    @Autowired
    private BVoyageDataMapper voyageDataMapper;

    @Override
    public List<ShipInfoVo> queryShip(String item) {
        List<BVoyageData> voyageDataList = voyageDataMapper.queryShip(item);
        return voyageDataList.stream().map(data -> ShipInfoVo.makeVo(data, item)).collect(Collectors.toList());
    }

    @Override
    public List<ShipPointVo> queryArea(QueryAreaShipDto areaShipDto) {
        areaShipDto.setRandPoint((18 - areaShipDto.getZoom()) * 11);
        return voyageDataMapper.queryArea(areaShipDto).stream().peek(ShipPointVo::splitInfo).collect(Collectors.toList());
    }
}
