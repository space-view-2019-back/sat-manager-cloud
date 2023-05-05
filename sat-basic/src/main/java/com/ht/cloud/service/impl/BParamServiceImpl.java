package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.ColumnGroup;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.SatelliteKeyGroup;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BParamMapper;
import com.ht.cloud.dto.param.ParamJoinParamDTO;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.vo.param.ParamJoinParamVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
@Service
public class BParamServiceImpl extends ServiceImpl<BParamMapper, BParam> implements IBParamService {

    @Autowired
    private BParamMapper paramMapper;

    @Autowired
    private IRedisService redisService;

    @Override
    public IPage<BParam> queryBySatellites(Page<BParam> page, List<Long> satelliteIds) {
        return paramMapper.queryBySatellites(page, satelliteIds);
    }

    @Override
    public CommonResponse<ParamJoinParamVO> joinParam(ParamJoinParamDTO query) {
        ParamJoinParamVO vo = new ParamJoinParamVO();
        List<BParamData> allParaDataList = new ArrayList<>();

        List<SatelliteKeyGroup> subParDataList = ServiceUtil.serviceUtil.getKeyGroups(query.getSubList());
        List<SatelliteKeyGroup> mainParDataList = ServiceUtil.serviceUtil.getKeyGroups(query.getMainList());

        if (CollectionUtil.isEmpty(subParDataList)
                || CollectionUtil.isEmpty(mainParDataList)) {
            return CommonResponse.success(vo);
        }
        //按卫星分组
        Map<Long, List<SatelliteKeyGroup>> mainParDataGroup = mainParDataList.stream().collect(Collectors.groupingBy(SatelliteKeyGroup::getSatelliteId)),
                subParDataGroup = subParDataList.stream().collect(Collectors.groupingBy(SatelliteKeyGroup::getSatelliteId));
        if (mainParDataGroup.size() != subParDataGroup.size()
                || mainParDataGroup.size() != 1) {
            return CommonResponse.error("卫星选项不匹配，请重选");
        }
        List<Object> paramIdList= new ArrayList<>();
        paramIdList.addAll(mainParDataGroup.values().stream().collect(Collectors.toList()));
        paramIdList.addAll(subParDataGroup.values().stream().collect(Collectors.toList()));
        Map<Long,BParam> paramMap = new HashMap<>();
        //拿到参数缓存信息
        redisService.hGetBatch(RedisGlobalConstant.HASH_SMC_HEALTHMONITOR_PARAM_PARAMID,paramIdList).stream().forEach(paramObject->{
            BParam param = JacksonUtil.parseObject(paramObject.toString(), BParam.class);
            if(ObjectUtil.isNull(param)){
                paramMap.put(param.getId(),param);
            }
        });
        List<ColumnGroup> columnList = new ArrayList<>();
        mainParDataGroup.forEach((satellite, parList) -> {
            parList.forEach(parInfo -> {
                BParam param = paramMap.get(parInfo.getOtherId());
                columnList.add(new ColumnGroup(param.getParaName(), parInfo.transKey()));
            });
        });

        subParDataGroup.forEach((satellite, parList) -> {
            parList.forEach(parInfo -> {
                BParam param = paramMap.get(parInfo.getOtherId());
                columnList.add(new ColumnGroup(param.getParaName(), parInfo.transKey()));
            });
        });
//        mainParDataGroup.forEach((satellite, parList) -> {
//            Long satelliteId = Long.valueOf(satellite);
//            sateliteService.initDataSource(satelliteId);
//            String satDesc = ServiceUtil.instance.getSatDescMap().getOrDefault(String.valueOf(satelliteId), AitGlobalConstant.UNKNOWN_CH);
//            //先查询指令日志
//            List<SParadata> mainDataList = lambdaQuery().between(SParadata::getStmItime, query.getStartTime(), query.getEndTime()).in(SParadata::getStmCode, mainParDataGroup.get(satellite).stream().map(item -> item.getSatCode()).collect(Collectors.toList())).list();
//            if (CollectionUtil.isNotEmpty(mainDataList)) {
//                mainDataList.forEach(item -> {
//                    item.setSatelliteDesc(satDesc);
//                    item.getParaDataGroup().put(item.getStmCode(), item);
//                });
//                List<LocalDateTime> timeList = mainDataList.stream().map(item -> item.getStmItime()).collect(Collectors.toList());
//                List<TimeGroup> timeGroupList = ToolsUtils.groupTime(timeList, query.getJoinTime());
//                LambdaQueryChainWrapper<SParadata> paramDataLambdaQuery = lambdaQuery();
//                timeGroupList.forEach(timeGroup -> {
//                    paramDataLambdaQuery.or(i1 -> i1.between(SParadata::getStmItime, timeGroup.getStartTime(), timeGroup.getEndTime()));
//                });
//
//                List<SParadata> paradataList = paramDataLambdaQuery.in(SParadata::getStmCode, subParDataGroup.get(satellite).stream().map(item -> item.getSatCode()).collect(Collectors.toList())).list();
//                //按时间分组聚合
//                Map<LocalDateTime, SParadata> commandMap = mainDataList.stream().collect(Collectors.toMap(e -> e.getStmItime(), e -> e));
//                Map<LocalDateTime, List<SParadata>> paramGroupMap = paradataList.stream().collect(Collectors.groupingBy(SParadata::getStmItime));
//
//                Set<LocalDateTime> timeSet = new HashSet<>();
//                timeSet.addAll(commandMap.keySet());
//                timeSet.addAll(paramGroupMap.keySet());
//
//                timeSet.forEach((time) -> {
//                    List<SParadata> sParadataList = paramGroupMap.get(time);
//                    SParadata addEty = commandMap.get(time);
//                    if (ObjectUtil.isNull(addEty)) {
//                        addEty = new SParadata();
//                    }
//                    if (CollectionUtil.isNotEmpty(sParadataList)) {
//                        //新增，paradata的时间
//                        if (StrUtil.isEmpty(addEty.getSatelliteDesc())) {
//                            addEty.setSatelliteDesc(satDesc);
//                            addEty.setStmItime(sParadataList.get(0).getStmItime());
//                        }
//                        for (SParadata paradata : sParadataList) {
//                            addEty.getParaDataGroup().put(paradata.getStmCode(), paradata);
//                        }
//                    }
//                    allParaDataList.add(addEty);
//                });
//            }
//        });
//        CollectionUtil.sort(allParaDataList, Comparator.comparing(SParadata::getStmItime));
        vo.setParaList(allParaDataList);
        vo.setColumnList(columnList);
        return CommonResponse.success(vo);
    }
}
