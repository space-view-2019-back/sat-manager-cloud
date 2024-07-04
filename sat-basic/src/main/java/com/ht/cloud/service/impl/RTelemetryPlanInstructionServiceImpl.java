package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.date.DatePattern;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.RTelemetryPlanInstructionMapper;
import com.ht.cloud.model.dto.ins.InsJoinParamDTO;
import com.ht.cloud.model.entity.BInstruction;
import com.ht.cloud.model.entity.BParamData;
import com.ht.cloud.model.entity.RTelemetryPlanInstruction;
import com.ht.cloud.model.vo.ins.InstructionJoinVo;
import com.ht.cloud.service.IBInstructionService;
import com.ht.cloud.service.IRTelemetryPlanInstructionService;
import com.ht.cloud.service.feign.SatTelemetryFeignService;
import com.ht.cloud.utils.ExtendedStpUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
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

    @Autowired
    private SatTelemetryFeignService satTelemetryFeignService;

    @Autowired
    private IBInstructionService instructionService;

    @Override
    public void updateUploadInstructionSort(Long satelliteId, Integer sort) {
        telemetryPlanInstructionMapper.updateUploadInstructionSort(satelliteId, sort);
    }

    @Override
    public List<InstructionJoinVo> joinParam(InsJoinParamDTO query) {
        List<InstructionJoinVo> retList = new ArrayList<>();
        Map<Long, BInstruction> instructionMap = instructionService.lambdaQuery().select(BInstruction::getId, BInstruction::getCode, BInstruction::getName).in(BInstruction::getId, query.getMainList()).list()
                .stream().collect(Collectors.toMap(BInstruction::getId, e -> e));

        List<InstructionJoinVo> instructionJoinVoList = telemetryPlanInstructionMapper.queryInsSendLog(query);
        if (CollectionUtil.isEmpty(instructionMap)
                || CollectionUtil.isEmpty(instructionJoinVoList)) {
            return retList;
        }
        //指令代号赋值
        instructionJoinVoList.forEach(item -> {
            BInstruction instruction = instructionMap.get(item.getInsId());
            if (ObjectUtil.isNotNull(instruction)) {
                item.setInsDesc(instruction.getName());
                item.setInsCode(instruction.getCode());
            }
            item.setSatelliteTimeFmt(LocalDateTimeUtil.format(item.getSatelliteTime(), DatePattern.NORM_DATETIME_MS_PATTERN));
        });

        LocalDateTime startTime = instructionJoinVoList.get(0).getSatelliteTime().minusSeconds(query.getJoinTime());
        LocalDateTime endTime = CollectionUtil.getLast(instructionJoinVoList).getSatelliteTime().plusSeconds(query.getJoinTime());

        Map<String, List<BParamData>> paramDataMap = satTelemetryFeignService.queryParam(query.transQuery(startTime, endTime)).getInfo();
        Map<String, List<InstructionJoinVo>> joinVoMap = instructionJoinVoList.stream().collect(Collectors.groupingBy(InstructionJoinVo::getSatelliteTimeFmt));
        List<BParamData> emptyList = new ArrayList<>();
        //时间合并排序
        List<String> timeList = new ArrayList<>();
        timeList.addAll(paramDataMap.keySet());
        timeList.addAll(joinVoMap.keySet());
        timeList.stream().sorted().collect(Collectors.toList());

        timeList.forEach(timeKey -> {
            List<InstructionJoinVo> joinVoList = joinVoMap.get(timeKey);
            InstructionJoinVo addJoinVo;
            if (CollectionUtil.isNotEmpty(joinVoList)) {
                //日志合并
                addJoinVo = joinVoList.get(0);
                addJoinVo.setSendDescList(joinVoList.stream().sorted(Comparator.comparing(InstructionJoinVo::getInsertTime)).map(item -> item.getSendDesc()).collect(Collectors.toList()));
            } else {
                addJoinVo = InstructionJoinVo.emptyVo(timeKey);
            }
            addJoinVo.setParaDataGroup(paramDataMap.getOrDefault(addJoinVo.getSatelliteTimeFmt(), emptyList).stream().collect(Collectors.toMap(BParamData::getParamId, e -> e)));
            retList.add(addJoinVo);
        });
        return retList;
    }

    @Override
    public void updateApplicationInfo(Long applicationId, String updateMsg) {
        telemetryPlanInstructionMapper.updateApplicationInfo(applicationId, ExtendedStpUtil.getLoginInfo().getNickname(), updateMsg);
    }
}
