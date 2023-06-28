package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.RequestSelectData;
import com.ht.cloud.bo.RequestSelectDetailData;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BParamMapper;
import com.ht.cloud.dto.QuerySatelliteDataDTO;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.SCommandlog;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.*;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.ToolsUtils;
import com.ht.cloud.vo.SelectVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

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
 * @since 2022-11-22
 */
@Service
public class BParamServiceImpl extends ServiceImpl<BParamMapper, BParam> implements IBParamService {

    @Autowired
    private IGSateliteService sateliteService;

    @Autowired
    private BParamMapper paramMapper;

    @Autowired
    private IGStyleService styleService;

    @Autowired
    private IBPkgService pkgService;

    @Autowired
    private IRedisService redisService;

    @Override
    public List<SelectVO> getParamList(QuerySatelliteDataDTO query) {
        //先获取包列表
        List<SelectVO> satelliteList = pkgService.getPackageList(query,false);
        satelliteList.forEach(satItem->{
            RequestSelectData selectData = ServiceUtil.instance.getMd5CacheMap().get(satItem.getValue());
            List<RequestSelectDetailData> detailData =  selectData.getDetailData();
            CountDownLatch countDownLatch = new CountDownLatch(detailData.size());
            detailData.forEach(satInfo->{
                CachedThreadPoolSingleton.getInstance().execute(()->{
                    satItem.getChildren().addAll(getParamList(satInfo));
                    countDownLatch.countDown();
                });
            });
            try {
                countDownLatch.await(600, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        });
        return satelliteList;
    }

    @Override
    public List<SelectVO> getComParamTree(QuerySatelliteDataDTO query) {
        Integer satSize = query.getSatelliteIdList().size();
        //先获取包列表
        List<SelectVO> satelliteList = pkgService.getPackageList(query, false);
        Map<String, SelectVO> tmpVOMap = new HashMap<>();
        List<SelectVO> retVoList = new ArrayList<>();

        Map<String, List<RequestSelectDetailData>> checkPkgMap = new HashMap<>();
        /* 包区分 */
        satelliteList.forEach(satItem -> {
            RequestSelectData selectData = ServiceUtil.instance.getMd5CacheMap().get(satItem.getValue());
            List<RequestSelectDetailData> detailData = selectData.getDetailData();
            detailData.forEach(satInfo -> {
                List<RequestSelectDetailData> checkPkgList = checkPkgMap.getOrDefault(satInfo.getSatCode(), new ArrayList<>());
                if (CollectionUtil.isEmpty(checkPkgList)) {
                    checkPkgMap.put(satInfo.getSatCode(), checkPkgList);
                    tmpVOMap.put(satInfo.getSatCode(), new SelectVO(satItem.getLabel(), satItem.getValue()));
                }
                checkPkgList.add(satInfo);
            });
        });

        /* 先去除没有包交集的数据,再遍历每个包 */
        checkPkgMap.keySet().stream().filter(item -> checkPkgMap.get(item).size() == satSize).forEach(item -> {

            List<SelectVO> children = new ArrayList<>();
            checkPkgMap.get(item).forEach(satInfo -> {
                children.addAll(getParamList(satInfo).stream().map(subItem -> {
                    return new SelectVO(subItem.getLabel(), ToolsUtils.extractAitCode(subItem.getValue()));
                }).collect(Collectors.toList()));
            });

            /* 交集包过滤 */
            Map<String, List<SelectVO>> groupInfo = children.stream().collect(Collectors.groupingBy(SelectVO::getLabel));

            List<SelectVO> paramChildren = new ArrayList<>();
            groupInfo.keySet().stream().filter(paramItem -> groupInfo.get(paramItem).size() == satSize)
                    .forEach(paramItem -> {
                        paramChildren.add(groupInfo.get(paramItem).get(0));
             });
            if(CollectionUtil.isNotEmpty(paramChildren)){
                SelectVO pkgVo = tmpVOMap.get(item);
                pkgVo.setChildren(paramChildren);
                retVoList.add(pkgVo);
            }
        });
        Collections.sort(retVoList, Comparator.comparing(SelectVO::getLabel));
        return retVoList;
    }


    private  List<SelectVO> getParamList(RequestSelectDetailData satItem) {
        /*ait_型号_星_code */
        Long sId = Long.valueOf(satItem.getBatchCode());
        String redisKey = String.format("%s_%s",satItem.getBatchCode(),satItem.getSatCode());
        Object redisObj = redisService.hGet(RedisGlobalConstant.STRING_SMC_AIT_PARAM,redisKey);
        if(ObjectUtil.isNotNull(redisObj)){
            return JacksonUtil.parseObject(redisObj.toString(), new TypeReference<List<SelectVO>>() {
            });
        }
        Long tId = Long.valueOf(satItem.getStyleCode());
        styleService.initDataSource(tId);
        List<BParam> paramList = lambdaQuery().eq(BParam::getParentGuid,sId).orderByAsc(BParam::getParaCode).list();

        List<SelectVO> paramVoList = new ArrayList<>();
        if(CollectionUtil.isNotEmpty(paramList)){
            paramList = paramList.stream().filter(item->item.getPkgCode().equals(satItem.getSatCode())).collect(Collectors.toList());
            paramList.forEach(item->{
                ServiceUtil.instance.getParamMap().put(ToolsUtils.getAitParamCode(sId,item.getParaCode()),item);
            });
            paramVoList =  paramList.stream().map(item->new SelectVO(String.format("%s_%s",item.getParaCode(),item.getParaName()),ToolsUtils.getAitParamCode(sId,item.getParaCode()))).collect(Collectors.toList());
        }
        Collections.sort(paramVoList, Comparator.comparing(SelectVO::getLabel));
        redisService.hSet(RedisGlobalConstant.STRING_SMC_AIT_PARAM,redisKey,JacksonUtil.toJsonString(paramVoList));
        return paramVoList;
    }

}
