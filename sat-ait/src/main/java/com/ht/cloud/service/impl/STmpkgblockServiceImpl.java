package com.ht.cloud.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.ListUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.bo.AitPkgData;
import com.ht.cloud.bo.RequestSelectData;
import com.ht.cloud.bo.RequestSelectDetailData;
import com.ht.cloud.constant.AitGlobalConstant;
import com.ht.cloud.dto.QueryPackageDTO;
import com.ht.cloud.entity.STmpkgblock;
import com.ht.cloud.dao.mapper.STmpkgblockMapper;
import com.ht.cloud.enums.RequestSelectType;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IGSateliteService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.ISTmpkgblockService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.utils.ServiceUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
@Service
public class STmpkgblockServiceImpl extends ServiceImpl<STmpkgblockMapper, STmpkgblock> implements ISTmpkgblockService {
    @Autowired
    private STmpkgblockMapper tmpkgblockMapper;

    @Autowired
    private IGSateliteService sateliteService;

    @Autowired
    private IRedisService redisService;


    @Override
    public List<STmpkgblock> listPage(QueryPackageDTO query) {
        List<RequestSelectDetailData> detailData = new ArrayList<>();
        for (String pkgCode:  query.getPkgCodeList()) {
            RequestSelectData selectData = ServiceUtil.instance.getMd5CacheMap().get(pkgCode);
            if(ObjectUtil.isEmpty(selectData) || !RequestSelectType.PKG.equals(selectData.getType()) ){
                continue;
            }
            detailData.addAll(selectData.getDetailData());
        }
        Map<String,List<RequestSelectDetailData>> groupQueryMap =  detailData.stream().collect(Collectors.groupingBy(RequestSelectDetailData::getBatchCode));
        CountDownLatch countDownLatch = new CountDownLatch(groupQueryMap.size());
        List<STmpkgblock>  retList = new ArrayList<>();
        groupQueryMap.forEach((satellite,pckCodeList)->{
            String styleId = pckCodeList.get(0).getStyleCode();
            CachedThreadPoolSingleton.getInstance().execute(()->{
                Long satelliteId = Long.valueOf(satellite);
                sateliteService.initDataSource(satelliteId);
                QueryPackageDTO sQuery = new QueryPackageDTO();
                BeanUtil.copyProperties(query,sQuery);
                sQuery.setPkgCodeSet(pckCodeList.stream().map(item->item.getSatCode()).collect(Collectors.toSet()));
                List<STmpkgblock>  tmpkgblockList =  tmpkgblockMapper.listPage(sQuery);
                String satDescObj = ServiceUtil.instance.getSatDescMap().get(String.valueOf(satelliteId));
                String satDesc = ObjectUtil.isNull(satDescObj)? AitGlobalConstant.UNKNOWN_CH:satDescObj;
                tmpkgblockList.forEach(item->{
                    item.setSatelliteGuid(satelliteId);
                    item.setSatelliteDesc(satDesc);
                    item.setCodeDesc(ServiceUtil.instance.getPkgDescMap().getOrDefault(String.format("%s_%s_%s_%s",RequestSelectType.SAT.getType(),styleId, satelliteId,item.getStCode()),AitGlobalConstant.UNKNOWN_CH));
                });
                retList.addAll(tmpkgblockList);
                countDownLatch.countDown();
            });
        });
        try {
            countDownLatch.await(600, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        return retList;
    }
}
