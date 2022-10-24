package com.ht.cloud.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.entity.BSatellite;
import com.ht.cloud.enums.ProviderTcpTypeEnum;
import com.ht.cloud.utils.ServiceUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BProviderTcpMapper;
import com.ht.cloud.entity.BProviderTcp;
import com.ht.cloud.service.IBProviderTcpService;

import cn.hutool.core.collection.CollectionUtil;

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

    @Override
    public List<BProviderTcp> queryProviderTcp(ProviderTcpTypeEnum type, Boolean isServer) {
        List<BProviderTcp> retList = new ArrayList<>();
        if(ProviderTcpTypeEnum.WEBSOCKET.equals(type)){
            return  providerTcpMapper.queryProviderTcp(type, ServiceUtil.instance.isTest(), isServer);
        }
        /* 按照IP+端口聚合分组 */
        Map<String,List<BProviderTcp>> groupMap = providerTcpMapper.queryProviderTcp(type, ServiceUtil.instance.isTest(), isServer).stream().collect(Collectors.groupingBy(e->e.getHost()+"_"+e.getPort()));
        groupMap.forEach((key,valList)->{
            BProviderTcp first = valList.get(0);
            first.getSatelliteSet().add(first.getTempSatellite());
            first.getTempSatellite().setCatalogNumber(first.getCatalogNumber(first.getTempSatellite().getCatalogNumber()));
            valList.forEach(item->{
                if(ObjectUtil.notEqual(first.getId(),item.getId())){
                    BSatellite satellite =  item.getTempSatellite();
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
        List<BProviderTcp> list =providerTcpMapper.getProviderTcp(providerId, satelliteId, type, ServiceUtil.instance.isTest());
        if (CollectionUtil.isNotEmpty(list)) {
            return getSingleProviderTcp(list.get(0));
        }
        return null;
    }

    @Override
    public List<BSatellite> getEqualsHostSatellite(BProviderTcp tcpInfo) {
        return providerTcpMapper.getEqualsHostSatellite(tcpInfo);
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
        retInfo.getSatelliteSet().add(retInfo.getTempSatellite());
        return retInfo;
    }
}
