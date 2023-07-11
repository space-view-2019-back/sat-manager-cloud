package com.ht.cloud.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.RequestSelectData;
import com.ht.cloud.bo.RequestSelectDetailData;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dto.QuerySatelliteDataDTO;
import com.ht.cloud.entity.BPkg;
import com.ht.cloud.dao.mapper.BPkgMapper;
import com.ht.cloud.enums.RequestSelectType;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IBPkgService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.service.IGSateliteService;
import com.ht.cloud.service.IGStyleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.utils.ToolsUtils;
import com.ht.cloud.vo.SelectVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Collectors;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wang
 * @since 2022-11-17
 */
@Slf4j
@Service
public class BPkgServiceImpl extends ServiceImpl<BPkgMapper, BPkg> implements IBPkgService {

    @Autowired
    private BPkgMapper pkgMapper;

    @Autowired
    private IGStyleService styleService;

    @Autowired
    private IGSateliteService sateliteService;

    @Autowired
    private IRedisService redisService;

    @Override
    public List<SelectVO> getPackageList(QuerySatelliteDataDTO query,boolean init) {
        List<String>  filterList = ToolsUtils.filterNormalList(query.getSatelliteIdList());
        List<SelectVO> addList = new ArrayList<>();
        for (String satItem:filterList) {
            RequestSelectData selectData = ServiceUtil.instance.getMd5CacheMap().get(satItem);
            List<RequestSelectDetailData> detailData =  selectData.getDetailData();
            detailData.forEach(satInfo->{
                addList.addAll(getPackageList(satInfo));
            });
        }
        List<SelectVO> retList = new ArrayList<>();
        addList.stream().collect(Collectors.groupingBy(SelectVO::getLabel)).forEach((item,itemList)->{
            SelectVO vo = new SelectVO(item,StrUtil.EMPTY);
            RequestSelectData pkgData = RequestSelectData.builder().type(RequestSelectType.PKG).build();
            pkgData.setDetailData(itemList.stream().map(itemVo->{
                String [] values = itemVo.getValue().split(StrUtil.UNDERLINE);
                return RequestSelectDetailData.builder().styleCode(values[1]).batchCode(values[2]).satCode(values[3]).build();
            }).collect(Collectors.toList()));
            vo.setValue(ServiceUtil.instance.putMd5Cache(pkgData));
            retList.add(vo);
        });
        Collections.sort(retList, Comparator.comparing(SelectVO::getLabel));
        return retList;
    }

    private List<SelectVO> getPackageList(RequestSelectDetailData satInfo) {
        Long sId = Long.valueOf(satInfo.getSatCode()),tId = Long.valueOf(satInfo.getStyleCode());
        String redisKey = satInfo.toString();
        Object redisObj = redisService.hGet(RedisGlobalConstant.STRING_SMC_AIT_PACKAGE,redisKey);
        if(ObjectUtil.isNotNull(redisObj)){
            return JacksonUtil.parseObject(redisObj.toString(), new TypeReference<List<SelectVO>>() {
            });
        }
        styleService.initDataSource(tId);
        List<SelectVO> pktList = pkgMapper.getPackageList(tId,sId);
        for (SelectVO item: pktList) {
            ServiceUtil.instance.getPkgDescMap().put(item.getValue(),item.getLabel());
        }
        redisService.hSet(RedisGlobalConstant.STRING_SMC_AIT_PACKAGE,redisKey,JacksonUtil.toJsonString(pktList));
        return pktList;
    }
}
