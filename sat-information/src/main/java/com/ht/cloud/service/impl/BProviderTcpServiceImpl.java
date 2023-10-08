package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BProviderTcpMapper;
import com.ht.cloud.model.entity.BProviderTcp;
import com.ht.cloud.model.entity.BSatellite;
import com.ht.cloud.model.enums.ProviderTcpTypeEnum;
import com.ht.cloud.service.IBProviderTcpService;
import com.ht.cloud.service.IBSatelliteService;
import com.ht.cloud.utils.ServiceUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author wh
 * @since 2021-05-24
 */
@Service
public class BProviderTcpServiceImpl extends ServiceImpl<BProviderTcpMapper, BProviderTcp>
    implements IBProviderTcpService {

    @Autowired
    private BProviderTcpMapper providerTcpMapper;

    @Autowired
    private IBSatelliteService satelliteService;

    @Override
    public List<BProviderTcp> queryProviderTcp(ProviderTcpTypeEnum type, Boolean isServer) {
        List<BProviderTcp> retList = providerTcpMapper.queryProviderTcp(type, ServiceUtil.instance.isTest(), isServer);
        if(ProviderTcpTypeEnum.WEBSOCKET.equals(type)){
            return  retList;
        }
        /* 按照IP+端口聚合分组 */
        return groupHost(retList);
    }

    private List<BProviderTcp> groupHost(List<BProviderTcp> providerTcpList){
        List<BProviderTcp> retList = new ArrayList<>();
        Map<String,List<BProviderTcp>> groupMap =providerTcpList.stream().collect(Collectors.groupingBy(e->e.getHost()+"_"+e.getPort()));
        groupMap.forEach((key,valList)-> {
            BProviderTcp first = valList.get(0);
            first.getSatelliteSet().add(first.getTempSatellite());
            first.getTempSatellite().setCatalogNumber(first.getCatalogNumber(first.getTempSatellite().getCatalogNumber()));
            valList.forEach(item -> {
                if (ObjectUtil.notEqual(first.getId(), item.getId())) {
                    BSatellite satellite = item.getTempSatellite();
                    satellite.setCatalogNumber(item.getCatalogNumber(item.getTempSatellite().getCatalogNumber()));
                    first.getSatelliteSet().add(satellite);
                }
            });
            retList.add(first);
        });
        return retList;
    }

    @Override
    public BProviderTcp getProviderTcp(Long providerId, Long satelliteId, ProviderTcpTypeEnum type) {
        List<BProviderTcp> list = providerTcpMapper.getProviderTcp(providerId, satelliteId, type, ServiceUtil.instance.isTest());
        if (CollectionUtil.isNotEmpty(list)) {
            return getSingleProviderTcp(list.get(0));
        }
        return null;
    }

    @Override
    public BProviderTcp groupProviderTcp(BProviderTcp tcpInfo) {
        List<BProviderTcp> providerTcpList = providerTcpMapper.getProviderTcpList(tcpInfo);
        if(CollectionUtil.isNotEmpty(providerTcpList)){
            List<BProviderTcp> groupInfo = groupHost(providerTcpList);
            return groupInfo.get(0);
        }
        return  null;
    }

    @Override
    /*这里复查，确保多星共用一个TCP的情况*/
    public BProviderTcp getSingleProviderTcp(BProviderTcp  queryInfo){
        queryInfo.setIsDisable(false);
        BProviderTcp  retInfo = providerTcpMapper.getSingleProviderTcp(queryInfo);
        if(ObjectUtil.isEmpty(retInfo)){
            queryInfo.setIsDisable(true);
            retInfo = providerTcpMapper.getSingleProviderTcp(queryInfo);
        }
        //规避多星对应同一个端口
        BSatellite satellite =  retInfo.getTempSatellite();
        satellite.setCatalogNumber(retInfo.getCatalogNumber(retInfo.getTempSatellite().getCatalogNumber()));
        retInfo.getSatelliteSet().add(retInfo.getTempSatellite());
        return retInfo;
    }
}
