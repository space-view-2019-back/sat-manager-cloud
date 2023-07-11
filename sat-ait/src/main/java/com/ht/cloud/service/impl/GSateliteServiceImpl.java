package com.ht.cloud.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.AitDataSourceProperty;
import com.ht.cloud.bo.RequestSelectData;
import com.ht.cloud.bo.RequestSelectDetailData;
import com.ht.cloud.constant.AitGlobalConstant;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.GSateliteMapper;
import com.ht.cloud.dto.QuerySatelliteDataDTO;
import com.ht.cloud.entity.GSatelite;
import com.ht.cloud.enums.RequestSelectType;
import com.ht.cloud.service.IGSateliteService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.ToolsUtils;
import com.ht.cloud.vo.SelectVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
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
public class GSateliteServiceImpl extends ServiceImpl<GSateliteMapper, GSatelite> implements IGSateliteService {

    @Autowired
    private GSateliteMapper sateliteMapper;

    @Autowired
    private IRedisService redisService;

    @Override
    public List<SelectVO> getStyleBatchSateliteList() {
        Object redisObj = redisService.get(RedisGlobalConstant.STRING_SMC_AIT_SATELLITE);
        if (ObjectUtil.isNotNull(redisObj)) {
            return JacksonUtil.parseObject(redisObj.toString(), new TypeReference<List<SelectVO>>() {
            });
        }
        List<SelectVO> selectVOS = sateliteMapper.getStyleBatchSateliteList();
        redisService.set(RedisGlobalConstant.STRING_SMC_AIT_SATELLITE, JacksonUtil.toJsonString(selectVOS));
        selectVOS.forEach(style -> {
            //基础信息
            RequestSelectData styleData = RequestSelectData.builder().type(RequestSelectType.ST).build();
            style.getChildren().forEach(batch -> {
                if (batch.getValue().contains(RequestSelectType.SAT.getType())) {
                    String satId = batch.getValue().substring(RequestSelectType.SAT.getType().length() + 1);
                    ServiceUtil.instance.getSatDescMap().put(satId, String.format("%s/%s", style.getLabel(), batch.getLabel()));
                    RequestSelectDetailData satData = RequestSelectDetailData.builder().styleCode(style.getValue()).satCode(satId).build();
                    batch.setSubId(batch.getValue());
                    batch.setValue(ServiceUtil.instance.putMd5Cache(RequestSelectData.builder().detailData(Arrays.asList(satData)).build()));
                    styleData.getDetailData().add(satData);
                } else {
                    RequestSelectData batchData =  RequestSelectData.builder().type(RequestSelectType.BT).build();
                    batch.getChildren().forEach(sat -> {
                        ServiceUtil.instance.getSatDescMap().put(sat.getValue(), String.format("%s/%s/%s", style.getLabel(), batch.getLabel(), sat.getLabel()));
                        RequestSelectDetailData satData = RequestSelectDetailData.builder().styleCode(style.getValue()).batchCode(batch.getValue()).satCode(sat.getValue()).build();
                        sat.setSubId(sat.getValue());
                        sat.setValue(ServiceUtil.instance.putMd5Cache(RequestSelectData.builder().detailData(Arrays.asList(satData)).build()));
                        batchData.getDetailData().add(satData);
                        styleData.getDetailData().add(satData);
                    });
//                    RequestSelectDetailData batDtlData = RequestSelectDetailData.builder().mainCode(style.getValue()).subCode(batch.getValue()).build();
//                    batchData.getDetailData().add(batDtlData);
                    batch.setValue(ServiceUtil.instance.putMd5Cache(batchData));
                }
            });
//            RequestSelectDetailData styleDtlData = RequestSelectDetailData.builder().mainCode(style.getValue()).subCode(style.getValue()).build();
//            styleData.getDetailData().add(styleDtlData);
            style.setValue(ServiceUtil.instance.putMd5Cache(styleData));
        });
        redisService.set(RedisGlobalConstant.STRING_SMC_AIT_SATELLITE, JacksonUtil.toJsonString(selectVOS));
        return selectVOS;
    }

    @Override
    public List<SelectVO> filterSateliteList(QuerySatelliteDataDTO query) {
        List<SelectVO> satelliteVos = getStyleBatchSateliteList();
        return ToolsUtils.transList(satelliteVos).stream().filter(item-> query.getSatelliteIdList().contains(item.getValue())).collect(Collectors.toList());
    }

    @Override
    public void initDataSource(Long satelliteUID) {
        GSatelite satelite =  getById(satelliteUID);
        if(ObjectUtil.isNull(satelite)){
            throw new RuntimeException("过程库卫星ID错误");
        }
        AitDataSourceProperty dataSourceProperty =   satelite.transDataSource();
        ServiceUtil.instance.addDataBases(dataSourceProperty);
        ServiceUtil.threadLocal.set(dataSourceProperty.getLockKey());
    }
}
