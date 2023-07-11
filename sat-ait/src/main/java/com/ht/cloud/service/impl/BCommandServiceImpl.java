package com.ht.cloud.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.RequestSelectData;
import com.ht.cloud.bo.RequestSelectDetailData;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dto.QuerySatelliteDataDTO;
import com.ht.cloud.entity.BCommand;
import com.ht.cloud.dao.mapper.BCommandMapper;
import com.ht.cloud.service.IBCommandService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.service.IGSateliteService;
import com.ht.cloud.service.IGStyleService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.ToolsUtils;
import com.ht.cloud.vo.SelectVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author wang
 * @since 2022-11-18
 */
@Service
public class BCommandServiceImpl extends ServiceImpl<BCommandMapper, BCommand> implements IBCommandService {

    @Autowired
    private IGStyleService styleService;

    @Autowired
    private BCommandMapper commandMapper;

    @Autowired
    private IGSateliteService sateliteService;

    @Autowired
    private IRedisService redisService;

    @Override
    public List<SelectVO> getCmdList(QuerySatelliteDataDTO query) {
        List<String>  filterList = ToolsUtils.filterNormalList(query.getSatelliteIdList());
        List<SelectVO> addList = new ArrayList<>();
        for (String satItem:filterList) {
            RequestSelectData selectData = ServiceUtil.instance.getMd5CacheMap().get(satItem);
            List<RequestSelectDetailData> detailData =  selectData.getDetailData();
            detailData.forEach(satInfo->{
                addList.addAll(getCmdList(satInfo));
            });
        }
        Collections.sort(addList, Comparator.comparing(SelectVO::getLabel));
        return addList;
    }

    private List<SelectVO> getCmdList(RequestSelectDetailData satInfo) {
        Long sId = Long.valueOf(satInfo.getSatCode()),tId = Long.valueOf(satInfo.getStyleCode());
        String redisKey = satInfo.toString();
        Object redisObj = redisService.hGet(RedisGlobalConstant.STRING_SMC_AIT_COMMAND,redisKey);
        if(ObjectUtil.isNotNull(redisObj)){
            return JacksonUtil.parseObject(redisObj.toString(), new TypeReference<List<SelectVO>>() {
            });
        }
        styleService.initDataSource(tId);
        List<SelectVO> retList = commandMapper.getCmdList(sId);
//        for (SelectVO item: retList) {
//            item.getChildren().forEach(cmdItem->{
//                ServiceUtil.instance.getCmdDescMap().put(cmdItem.getValue(),cmdItem.getLabel());
//            });
//            ServiceUtil.instance.getCmdDescMap().put(item.getValue(),item.getLabel());
//        }
        redisService.hSet(RedisGlobalConstant.STRING_SMC_AIT_COMMAND,redisKey,JacksonUtil.toJsonString(retList));
        return retList;

    }
}
