package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.ht.cloud.bo.*;
import com.ht.cloud.constant.AitGlobalConstant;
import com.ht.cloud.dto.PageDTO;
import com.ht.cloud.dto.QueryCmdDTO;
import com.ht.cloud.dto.QueryJoinParamDTO;
import com.ht.cloud.entity.SCommandlog;
import com.ht.cloud.dao.mapper.SCommandlogMapper;
import com.ht.cloud.entity.SParadata;
import com.ht.cloud.enums.RequestSelectType;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IGSateliteService;
import com.ht.cloud.service.ISCommandlogService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.service.ISParadataService;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.utils.ToolsUtils;
import com.ht.cloud.vo.CmdLogJoinParamVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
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
public class SCommandlogServiceImpl extends ServiceImpl<SCommandlogMapper, SCommandlog> implements ISCommandlogService {

    @Autowired
    private IGSateliteService sateliteService;

    @Autowired
    private ISParadataService paradataService;

    @Override
    public PageDTO<SCommandlog> listPage(QueryCmdDTO query) {
        List<String> satList =  ToolsUtils.filterSatIdList(query.getSatelliteGuidList());
        List<RequestSelectDetailData>  detailDataList = new ArrayList<>();
        if(CollectionUtil.isNotEmpty(satList)){
            satList.forEach(item->{
                RequestSelectData selectData = ServiceUtil.instance.getMd5CacheMap().get(item);
                if(ObjectUtil.isEmpty(selectData) || !RequestSelectType.SAT.equals(selectData.getType()) ){
                    return;
                }
                selectData.getDetailData().forEach(dtl->{
                    detailDataList.add(RequestSelectDetailData.builder().styleCode(dtl.getSatCode()).build());
                });
            });
        }else{
            detailDataList.addAll(ToolsUtils.filterAitIdList(query.getSatelliteGuidList(), RequestSelectType.CMD));
        }
        return queryIng(detailDataList,query);
    }

    @Override
    public CommonResponse<PageDTO<CmdLogJoinParamVO>> joinParam(QueryJoinParamDTO query) {
        PageDTO<CmdLogJoinParamVO> retPage = ToolsUtils.calcPageLimit(query);
        List<RequestSelectDetailData> parDataList =  ToolsUtils.filterAitIdList(query.getSubGuidList(), RequestSelectType.PAR);
        List<RequestSelectDetailData> cmdDataList =  ToolsUtils.filterAitIdList(query.getMainGuidList(), RequestSelectType.CMD);
        if(CollectionUtil.isEmpty(parDataList)
            || CollectionUtil.isEmpty(cmdDataList)){
            return CommonResponse.success(retPage);
        }

        CmdLogJoinParamVO vo = CmdLogJoinParamVO.builder().build();
        List<SCommandlog> cmdLogList = new ArrayList<>();
        ConcurrentHashMap<String,ColumnGroup> columnGroupMap = new ConcurrentHashMap<>();

        //按卫星分组
        Map<String,List<RequestSelectDetailData>>  parDataGroup = parDataList.stream().collect(Collectors.groupingBy(RequestSelectDetailData::getStyleCode)),
              cmdDataGroup = cmdDataList.stream().collect(Collectors.groupingBy(RequestSelectDetailData::getStyleCode));

        if(parDataGroup.size() != cmdDataGroup.size()){
            return CommonResponse.error("卫星选项不匹配，请重选");
        }
        CountDownLatch countDownLatch = new CountDownLatch(parDataGroup.size());

        parDataGroup.forEach((satellite,parList)->{
            CachedThreadPoolSingleton.getInstance().execute(()->{
                Long satelliteId = Long.valueOf(satellite);
                sateliteService.initDataSource(satelliteId);
                String satDesc = ServiceUtil.instance.getSatDescMap().getOrDefault(String.valueOf(satelliteId),AitGlobalConstant.UNKNOWN_CH);
                //先查询指令日志
                List<SCommandlog> commandlogList = lambdaQuery().between(SCommandlog::getScItime,query.getStartTime(),query.getEndTime()).in(SCommandlog::getScScode,cmdDataGroup.get(satellite).stream().map(item->item.getSatCode()).collect(Collectors.toList())).orderByDesc(SCommandlog::getScItime).last(query.getLimitSql()).list();
                if(CollectionUtil.isNotEmpty(commandlogList)){
                    commandlogList.forEach(item->{
                        item.setSatelliteDesc(satDesc);
                    });
                    parList.stream().forEach(parInfo->{
                        ColumnGroup columnGroup =  columnGroupMap.get(parInfo.getSatCode());
                        if(ObjectUtil.isEmpty(columnGroup)){
                            columnGroup = new ColumnGroup(ServiceUtil.instance.getParamMap().get(ToolsUtils.getAitParamCode(satelliteId,parInfo.getSatCode())).getParaName(), parInfo.getSatCode());
                            columnGroupMap.put(parInfo.getSatCode(),columnGroup);
                        }
                    });
                    List<LocalDateTime> timeList = commandlogList.stream().map(item->item.getScItime()).collect(Collectors.toList());
                    List<TimeGroup> timeGroupList = ToolsUtils.groupTime(timeList,query.getJoinTime());
                    LambdaQueryChainWrapper<SParadata> paramDataLambdaQuery = paradataService.lambdaQuery();
                    timeGroupList.forEach(timeGroup -> {
                        paramDataLambdaQuery.or(i1 -> i1.between(SParadata::getStmItime, timeGroup.getStartTime(), timeGroup.getEndTime()));
                    });
                    List<SParadata> paradataList =  paramDataLambdaQuery.in(SParadata::getStmCode,parList.stream().map(item->item.getSatCode()).collect(Collectors.toList())).list();

                    //按时间分组聚合
                    Map<LocalDateTime,SCommandlog> commandMap = commandlogList.stream().collect(Collectors.toMap(e->e.getScItime(),e->e));
                    Map<LocalDateTime,List<SParadata>> paramGroupMap = paradataList.stream().collect(Collectors.groupingBy(SParadata::getStmItime));

                   Set<LocalDateTime> timeSet = new HashSet<>();
                   timeSet.addAll(commandMap.keySet());
                   timeSet.addAll(paramGroupMap.keySet());

                    timeSet.forEach((time)->{
                        List<SParadata> sParadataList = paramGroupMap.get(time);
                        SCommandlog commandlog = commandMap.get(time);
                        if(ObjectUtil.isNull(commandlog)){
                            commandlog = new SCommandlog();
                        }
                        if(CollectionUtil.isNotEmpty(sParadataList)){
                            //新增，paradata的时间
                            if(StrUtil.isEmpty(commandlog.getSatelliteDesc())){
                                commandlog.setSatelliteDesc(satDesc);
                                commandlog.setScItime(sParadataList.get(0).getStmItime());
                            }
                            for (SParadata paradata : sParadataList) {
                                commandlog.getParaDataGroup().put(paradata.getStmCode(),paradata);
                            }
                        }
                        cmdLogList.add(commandlog);
                    });
                }
                countDownLatch.countDown();
            });
        });
        try {
            countDownLatch.await(600, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        CollectionUtil.sort(cmdLogList, Comparator.comparing(SCommandlog::getScItime));
        vo.setLogList(cmdLogList);
        vo.setColumnList(columnGroupMap.values().stream().collect(Collectors.toList()));
        retPage.setRecords(Arrays.asList(vo));
        return CommonResponse.success(retPage);
    }

    @Override
    public List<SCommandlog> queryInstructionLogs(String styleCode, LocalDateTime insLogStartTime, LocalDateTime insLogEndTime) {
        sateliteService.initDataSource(Long.valueOf(styleCode));
        return lambdaQuery().between(SCommandlog::getScItime,insLogStartTime,insLogEndTime).orderByDesc(SCommandlog::getScItime).list();
    }

    private PageDTO<SCommandlog> queryIng(List<RequestSelectDetailData>  detailDataList,QueryCmdDTO query){
        PageDTO<SCommandlog> retPage = ToolsUtils.calcPageLimit(query);
        List<SCommandlog> retList =  new ArrayList<>();
        if(CollectionUtil.isEmpty(detailDataList)){
            return retPage;
        }
        Map<String,List<RequestSelectDetailData>> groupQueryMap =  detailDataList.stream().collect(Collectors.groupingBy(RequestSelectDetailData::getStyleCode));
        CountDownLatch countDownLatch = new CountDownLatch(groupQueryMap.size());
        groupQueryMap.forEach((satellite,codeList)->{
            CachedThreadPoolSingleton.getInstance().execute(()->{
                Long satelliteId = Long.valueOf(satellite);
                sateliteService.initDataSource(satelliteId);
                Set<String> queryCodeSet = codeList.stream().filter(item->StrUtil.isNotEmpty(item.getSatCode())).map(item->item.getSatCode()).collect(Collectors.toSet());
                List<SCommandlog>  dataList =  lambdaQuery().in(CollectionUtil.isNotEmpty(queryCodeSet),SCommandlog::getScScode,queryCodeSet).between(SCommandlog::getScItime,query.getStartTime(),query.getEndTime()).orderByDesc(SCommandlog::getScItime).last(query.getLimitSql()).list();
                String satDescObj = ServiceUtil.instance.getSatDescMap().get(String.valueOf(satelliteId));
                String satDesc = StrUtil.isEmpty(satDescObj)? AitGlobalConstant.UNKNOWN_CH:satDescObj;
                dataList.forEach(item->{
                    item.setSatelliteDesc(satDesc);
                });
                retList.addAll(dataList);
                countDownLatch.countDown();
            });
        });
        try {
            countDownLatch.await(600, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        CollectionUtil.sort(retList, Comparator.comparing(SCommandlog::getScItime));
        retPage.setRecords(retList);
        return retPage;
    }
}
