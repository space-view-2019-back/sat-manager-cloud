package com.ht.cloud.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.RequestSelectData;
import com.ht.cloud.bo.RequestSelectDetailData;
import com.ht.cloud.constant.AitGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dao.mapper.SDatablockMapper;
import com.ht.cloud.dto.PageDTO;
import com.ht.cloud.dto.frame.QueryFrameDTO;
import com.ht.cloud.dto.frame.QueryFrameDetailDTO;
import com.ht.cloud.entity.SDatablock;
import com.ht.cloud.entity.STmpkgblock;
import com.ht.cloud.enums.RequestSelectType;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IGSateliteService;
import com.ht.cloud.service.ISDatablockService;
import com.ht.cloud.service.ISTmpkgblockService;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.ToolsUtils;
import com.ht.cloud.vo.FrameDetailVO;
import org.apache.poi.ss.formula.functions.T;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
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
public class SDatablockServiceImpl extends ServiceImpl<SDatablockMapper, SDatablock> implements ISDatablockService {

    @Autowired
    private  SDatablockMapper datablockMapper;

    @Autowired
    private  IGSateliteService sateliteService;

    @Autowired
    private ISTmpkgblockService tmpkgblockService;

    @Override
    public PageDTO<SDatablock> listPage(QueryFrameDTO query) {
        List<RequestSelectDetailData> detailData = new ArrayList<>();
        for (String pkgCode:  query.getSatelliteIdList()) {
            RequestSelectData selectData = ServiceUtil.instance.getMd5CacheMap().get(pkgCode);
            if(ObjectUtil.isEmpty(selectData) || !RequestSelectType.SAT.equals(selectData.getType()) ){
                continue;
            }
            detailData.addAll(selectData.getDetailData());
        }
        Map<String,List<RequestSelectDetailData>> groupQueryMap =  detailData.stream().collect(Collectors.groupingBy(RequestSelectDetailData::getSatCode));
        CountDownLatch countDownLatch = new CountDownLatch(groupQueryMap.size());
        PageDTO<SDatablock> retPage = ToolsUtils.calcPageLimit(query);
        List<SDatablock>  retList = new ArrayList<>();
        groupQueryMap.forEach((satellite,satCodeList)->{
            String styleId = satCodeList.get(0).getStyleCode();
            CachedThreadPoolSingleton.getInstance().execute(()->{
                Long satelliteId = Long.valueOf(satellite);
                sateliteService.initDataSource(satelliteId);
                List<SDatablock>  datablockList =  datablockMapper.listPage(query);
                if(CollectionUtil.isNotEmpty(datablockList)){
                    datablockList.forEach(item->{
                        item.setSatelliteId(satelliteId);
                    });
                    if(query.isQueryPkg()){
                        LocalDateTime endTime  = datablockList.get(0).getSdItime(),startTime = datablockList.get(datablockList.size()-1).getSdItime().plusSeconds(1);
                        Set<String> frameGuidList =  datablockList.stream().map(item->item.getGuId()).collect(Collectors.toSet());
                        Map<String,List<STmpkgblock>> pkgGroupMap =  tmpkgblockService.lambdaQuery().select(STmpkgblock::getStCode,STmpkgblock::getBlockId).between(STmpkgblock::getStItime,startTime,endTime).list().stream().filter(item->ObjectUtil.isNotNull(item.getBlockId())).collect(Collectors.groupingBy(STmpkgblock::getBlockId));
                        datablockList.forEach(item->{
                            item.setPkgList(pkgGroupMap.get(item.getGuId()));
                            if(CollectionUtil.isNotEmpty(item.getPkgList())){
                                item.getPkgList().forEach(pkgItem->{
                                    pkgItem.setCodeDesc(ServiceUtil.instance.getPkgDescMap().getOrDefault(String.format("%s_%s_%s_%s",RequestSelectType.SAT.getType(),styleId,satelliteId,pkgItem.getStCode()),AitGlobalConstant.UNKNOWN_CH));
                                });
                                Collections.sort(item.getPkgList(), Comparator.comparing(STmpkgblock::getStCode));
                            }
                        });
                    }
                    String satDesc = ServiceUtil.instance.getSatDescMap().getOrDefault(String.valueOf(satelliteId),AitGlobalConstant.UNKNOWN_CH);
                    datablockList.forEach(item->{
                        item.setSatelliteDesc(satDesc);
                    });
                }
                retList.addAll(datablockList);
                countDownLatch.countDown();
            });
        });
        try {
            countDownLatch.await(600, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        if(CollectionUtil.isNotEmpty(retList)){
            CollectionUtil.sort(retList,Comparator.comparing(SDatablock::getSdItime));
        }
        retPage.setRecords(retList);
        return retPage;
    }

    @Override
    public FrameDetailVO frameDetail(QueryFrameDetailDTO query) {
        Long satelliteId = Long.valueOf(query.getSatelliteId());
        sateliteService.initDataSource(satelliteId);
        return FrameDetailVO.builder()
                .datablock(lambdaQuery().eq (SDatablock::getGuId, query.getFrameId()).last(SystemGlobalConstant.LAST_ONE).one())
                .pkgList(tmpkgblockService.lambdaQuery().eq(STmpkgblock::getBlockId,query.getFrameId()).list().stream().sorted(Comparator.comparing(STmpkgblock::getStCode))
                        .collect(Collectors.toList()))
                .build();
    }

    @Override
    public String showBin(QueryFrameDetailDTO query) {
        Long satelliteId = Long.valueOf(query.getSatelliteId());
        sateliteService.initDataSource(satelliteId);
        SDatablock dataBlock = lambdaQuery().eq (SDatablock::getGuId, query.getFrameId()).last(SystemGlobalConstant.LAST_ONE).one();
        if(ObjectUtil.isNotNull(dataBlock)){
            return "未知数据";
        }
        return dataBlock.getSdBin();
    }
}
