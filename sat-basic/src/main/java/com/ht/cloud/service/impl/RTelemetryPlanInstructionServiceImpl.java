package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.ColumnGroup;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.SatelliteKeyGroup;
import com.ht.cloud.dao.mapper.RTelemetryPlanInstructionMapper;
import com.ht.cloud.dto.PageDTO;
import com.ht.cloud.dto.ins.InsJoinParamDTO;
import com.ht.cloud.entity.RTelemetryPlanInstruction;
import com.ht.cloud.entity.STelemetryPlanInstructionLog;
import com.ht.cloud.factory.CachedThreadPoolSingleton;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.utils.CommonUtil;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.vo.ins.InsLogJoinParamVO;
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
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-09-01
 */
@Service
public class RTelemetryPlanInstructionServiceImpl extends ServiceImpl<RTelemetryPlanInstructionMapper, RTelemetryPlanInstruction> implements IRTelemetryPlanInstructionService {

    @Autowired
    private RTelemetryPlanInstructionMapper telemetryPlanInstructionMapper;

    @Override
    public void updateUploadInstructionSort(Long satelliteId, Integer sort) {
        telemetryPlanInstructionMapper.updateUploadInstructionSort(satelliteId, sort);
    }


    @Override
    public CommonResponse<PageDTO<InsLogJoinParamVO>> joinParam(InsJoinParamDTO query) {
            PageDTO<InsLogJoinParamVO> retPage = CommonUtil.calcPageLimit(query);
            List<SatelliteKeyGroup> insDataList = ServiceUtil.serviceUtil.getKeyGroups(query.getMainList());
            List<SatelliteKeyGroup> parDataList = ServiceUtil.serviceUtil.getKeyGroups(query.getSubList());

            if(CollectionUtil.isEmpty(parDataList)
                    || CollectionUtil.isEmpty(insDataList)){
                return CommonResponse.success(retPage);
            }
            InsLogJoinParamVO vo = InsLogJoinParamVO.builder().build();
            List<RTelemetryPlanInstruction> cmdLogList = new ArrayList<>();
            ConcurrentHashMap<String, ColumnGroup> columnGroupMap = new ConcurrentHashMap<>();

            //按卫星分组
            Map<Long,List<SatelliteKeyGroup>> parDataGroup = parDataList.stream().collect(Collectors.groupingBy(SatelliteKeyGroup::getSatelliteId)),
                    cmdDataGroup = insDataList.stream().collect(Collectors.groupingBy(SatelliteKeyGroup::getSatelliteId));
            if(parDataGroup.size() != cmdDataGroup.size()){
                return CommonResponse.error("卫星选项不匹配，请重选");
            }
//            CountDownLatch countDownLatch = new CountDownLatch(parDataGroup.size());
//            parDataGroup.forEach((satellite,parList)->{
//                CachedThreadPoolSingleton.getInstance().execute(()->{
//                    Long satelliteId = Long.valueOf(satellite);

//                    //先查询指令日志
//                    List<STelemetryPlanInstructionLog> commandlogList = lambdaQuery().between(STelemetryPlanInstructionLog::getInsertTime,query.getStartTime(),query.getEndTime())
//                            .in(STelemetryPlanInstructionLog::getScScode,cmdDataGroup.get(satellite).stream().map(item->item.getSatCode()).collect(Collectors.toList())).orderByDesc(SCommandlog::getScItime).last(query.getLimitSql()).list();
//                    if(CollectionUtil.isNotEmpty(commandlogList)){
//                        commandlogList.forEach(item->{
//                            item.setSatelliteDesc(satDesc);
//                        });
//                        parList.stream().forEach(parInfo->{
//                            ColumnGroup columnGroup =  columnGroupMap.get(parInfo.getSatCode());
//                            if(ObjectUtil.isEmpty(columnGroup)){
//                                columnGroup = new ColumnGroup(ServiceUtil.instance.getParamMap().get(ToolsUtils.getAitParamCode(satelliteId,parInfo.getSatCode())).getParaName(), parInfo.getSatCode());
//                                columnGroupMap.put(parInfo.getSatCode(),columnGroup);
//                            }
//                        });
//                        List<LocalDateTime> timeList = commandlogList.stream().map(item->item.getScItime()).collect(Collectors.toList());
//                        List<TimeGroup> timeGroupList = ToolsUtils.groupTime(timeList,query.getJoinTime());
//                        LambdaQueryChainWrapper<SParadata> paramDataLambdaQuery = paradataService.lambdaQuery();
//                        timeGroupList.forEach(timeGroup -> {
//                            paramDataLambdaQuery.or(i1 -> i1.between(SParadata::getStmItime, timeGroup.getStartTime(), timeGroup.getEndTime()));
//                        });
//                        List<SParadata> paradataList =  paramDataLambdaQuery.in(SParadata::getStmCode,parList.stream().map(item->item.getSatCode()).collect(Collectors.toList())).list();
//
//                        //按时间分组聚合
//                        Map<LocalDateTime,SCommandlog> commandMap = commandlogList.stream().collect(Collectors.toMap(e->e.getScItime(),e->e));
//                        Map<LocalDateTime,List<SParadata>> paramGroupMap = paradataList.stream().collect(Collectors.groupingBy(SParadata::getStmItime));
//
//                        Set<LocalDateTime> timeSet = new HashSet<>();
//                        timeSet.addAll(commandMap.keySet());
//                        timeSet.addAll(paramGroupMap.keySet());
//
//                        timeSet.forEach((time)->{
//                            List<SParadata> sParadataList = paramGroupMap.get(time);
//                            SCommandlog commandlog = commandMap.get(time);
//                            if(ObjectUtil.isNull(commandlog)){
//                                commandlog = new SCommandlog();
//                            }
//                            if(CollectionUtil.isNotEmpty(sParadataList)){
//                                //新增，paradata的时间
//                                if(StrUtil.isEmpty(commandlog.getSatelliteDesc())){
//                                    commandlog.setSatelliteDesc(satDesc);
//                                    commandlog.setScItime(sParadataList.get(0).getStmItime());
//                                }
//                                for (SParadata paradata : sParadataList) {
//                                    commandlog.getParaDataGroup().put(paradata.getStmCode(),paradata);
//                                }
//                            }
//                            cmdLogList.add(commandlog);
//                        });
//                    }
//                    countDownLatch.countDown();
//                });
//            });
//            try {
//                countDownLatch.await(600, TimeUnit.SECONDS);
//            } catch (InterruptedException e) {
//                e.printStackTrace();
//            }
//            CollectionUtil.sort(cmdLogList, Comparator.comparing(SCommandlog::getScItime));
            vo.setLogList(cmdLogList);
            vo.setColumnList(columnGroupMap.values().stream().collect(Collectors.toList()));
            retPage.setRecords(Arrays.asList(vo));
            return CommonResponse.success(retPage);
        }
}
