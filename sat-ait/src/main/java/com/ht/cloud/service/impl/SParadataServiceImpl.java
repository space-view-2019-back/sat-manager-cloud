package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.bo.ColumnGroup;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.bo.RequestSelectDetailData;
import com.ht.cloud.bo.TimeGroup;
import com.ht.cloud.constant.AitGlobalConstant;
import com.ht.cloud.constant.SystemGlobalConstant;
import com.ht.cloud.dao.mapper.SParadataMapper;
import com.ht.cloud.dto.QueryJoinParamDTO;
import com.ht.cloud.dto.QueryParamDataDTO;
import com.ht.cloud.dto.QueryPkgParamDTO;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.entity.SParadata;
import com.ht.cloud.enums.RequestSelectType;
import com.ht.cloud.service.IGSateliteService;
import com.ht.cloud.service.ISParadataService;
import com.ht.cloud.utils.ServiceUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.utils.ToolsUtils;
import com.ht.cloud.vo.ParamJoinParamVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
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
public class SParadataServiceImpl extends ServiceImpl<SParadataMapper, SParadata> implements ISParadataService {


    @Autowired
    private IGSateliteService sateliteService;

    @Override
    public List<SParadata> listPage(QueryParamDataDTO query) {
        List<RequestSelectDetailData> parDataList =  ToolsUtils.filterAitIdList(query.getParamCodeList(), RequestSelectType.PAR);
        if(CollectionUtil.isEmpty(parDataList)){
            return new ArrayList<>();
        }
        //按卫星分组
        Map<String,List<RequestSelectDetailData>> parDataGroup = parDataList.stream().collect(Collectors.groupingBy(RequestSelectDetailData::getStyleCode));
        List<SParadata> retList = new ArrayList<>();
        for (String satellite:  parDataGroup.keySet()) {
            List<RequestSelectDetailData> parList = parDataGroup.get(satellite);
            Long satelliteId = Long.valueOf(satellite);
            sateliteService.initDataSource(satelliteId);
            List<SParadata> paradataList =  lambdaQuery().between(SParadata::getStmItime,query.getStartTime(),query.getEndTime()).in(SParadata::getStmCode,parList.stream().map(item->item.getSatCode()).collect(Collectors.toList())).eq(ObjectUtil.isNotNull(query.getFlag()),SParadata::getStmFlag,query.getFlag()).orderByDesc(SParadata::getStmItime).last(SystemGlobalConstant.LAST_100).list();
            Map<String,String> paramsMap = new HashMap<>();
            paradataList.stream().map(item->item.getStmCode()).collect(Collectors.toSet()).forEach(item->{
//                BParam param = ServiceUtil.instance.getParamMap().get(ToolsUtils.getAitParamCode(satelliteId,item));
                String satDesc = ServiceUtil.instance.getSatDescMap().getOrDefault(String.valueOf(satelliteId),AitGlobalConstant.UNKNOWN_CH);
                paramsMap.put(item,satDesc);
            });
            paradataList.forEach(item->item.setSatelliteDesc(paramsMap.get(item.getStmCode())));
            retList.addAll(paradataList);
        }
        return retList;
    }

    @Override
    public List<SParadata> getParamByPkg(QueryPkgParamDTO query) {
        sateliteService.initDataSource(query.getSatelliteGuid());
        List<SParadata> paraDataList = lambdaQuery().eq(SParadata::getStmItime,query.getPkgTime()).orderByAsc(SParadata::getStmCode).list();
        String checkCode =  query.getPkgCode();
        List<SParadata> retDataList =  paraDataList.stream().filter(item-> item.getStmCode().contains(checkCode)).collect(Collectors.toList());
        retDataList.forEach(data->{
            BParam param = ServiceUtil.instance.getParamMap().get(ToolsUtils.getAitParamCode(query.getSatelliteGuid(),data.getStmCode()));
            data.setCodeDesc(param.getParaName());
            data.setIndex(getIndex(param.getParaLen(),param.getOffset1()));
            data.setValueDesc(parseProcDesc(param.getValueDesc(),data.getStmValue().toString()));
        });
        return retDataList;
    }

    @Override
    public CommonResponse<ParamJoinParamVO> joinParam(QueryJoinParamDTO query) {
        ParamJoinParamVO vo = new ParamJoinParamVO();
        List<SParadata> allParaDataList = new ArrayList<>();

        List<RequestSelectDetailData> subParDataList = ToolsUtils.filterAitIdList(query.getSubGuidList(), RequestSelectType.PAR);
        List<RequestSelectDetailData> mainParDataList = ToolsUtils.filterAitIdList(query.getMainGuidList(), RequestSelectType.PAR);

        if (CollectionUtil.isEmpty(subParDataList)
                || CollectionUtil.isEmpty(mainParDataList)) {
            return CommonResponse.success(vo);
        }
        //按卫星分组
        Map<String, List<RequestSelectDetailData>> mainParDataGroup = mainParDataList.stream().collect(Collectors.groupingBy(RequestSelectDetailData::getStyleCode)),
                subParDataGroup = subParDataList.stream().collect(Collectors.groupingBy(RequestSelectDetailData::getStyleCode));
        if (mainParDataGroup.size() != subParDataGroup.size()
                || mainParDataGroup.size() != 1) {
            return CommonResponse.error("卫星选项不匹配，请重选");
        }
        List<ColumnGroup> columnList = new ArrayList<>();
        mainParDataGroup.forEach((satellite, parList) -> {
            Long satelliteId = Long.valueOf(satellite);
            parList.forEach(parInfo -> {
                columnList.add(new ColumnGroup(ServiceUtil.instance.getParamMap().get(ToolsUtils.getAitParamCode(satelliteId, parInfo.getSatCode())).getParaName(), parInfo.getSatCode()));
            });
        });
        subParDataGroup.forEach((satellite, parList) -> {
            Long satelliteId = Long.valueOf(satellite);
            parList.forEach(parInfo -> {
                columnList.add(new ColumnGroup(ServiceUtil.instance.getParamMap().get(ToolsUtils.getAitParamCode(satelliteId, parInfo.getSatCode())).getParaName(), parInfo.getSatCode()));
            });
        });
        mainParDataGroup.forEach((satellite, parList) -> {
            Long satelliteId = Long.valueOf(satellite);
            sateliteService.initDataSource(satelliteId);
            String satDesc = ServiceUtil.instance.getSatDescMap().getOrDefault(String.valueOf(satelliteId), AitGlobalConstant.UNKNOWN_CH);
            //先查询指令日志
            List<SParadata> mainDataList = lambdaQuery().between(SParadata::getStmItime, query.getStartTime(), query.getEndTime()).in(SParadata::getStmCode, mainParDataGroup.get(satellite).stream().map(item -> item.getSatCode()).collect(Collectors.toList())).list();
            if (CollectionUtil.isNotEmpty(mainDataList)) {
                mainDataList.forEach(item -> {
                    item.setSatelliteDesc(satDesc);
                    item.getParaDataGroup().put(item.getStmCode(), item);
                });
                List<LocalDateTime> timeList = mainDataList.stream().map(item -> item.getStmItime()).collect(Collectors.toList());
                List<TimeGroup> timeGroupList = ToolsUtils.groupTime(timeList, query.getJoinTime());
                LambdaQueryChainWrapper<SParadata> paramDataLambdaQuery = lambdaQuery();
                timeGroupList.forEach(timeGroup -> {
                    paramDataLambdaQuery.or(i1 -> i1.between(SParadata::getStmItime, timeGroup.getStartTime(), timeGroup.getEndTime()));
                });

                List<SParadata> paradataList = paramDataLambdaQuery.in(SParadata::getStmCode, subParDataGroup.get(satellite).stream().map(item -> item.getSatCode()).collect(Collectors.toList())).list();
                //按时间分组聚合
                Map<LocalDateTime, SParadata> commandMap = mainDataList.stream().collect(Collectors.toMap(e -> e.getStmItime(), e -> e));
                Map<LocalDateTime, List<SParadata>> paramGroupMap = paradataList.stream().collect(Collectors.groupingBy(SParadata::getStmItime));

                Set<LocalDateTime> timeSet = new HashSet<>();
                timeSet.addAll(commandMap.keySet());
                timeSet.addAll(paramGroupMap.keySet());

                timeSet.forEach((time) -> {
                    List<SParadata> sParadataList = paramGroupMap.get(time);
                    SParadata addEty = commandMap.get(time);
                    if (ObjectUtil.isNull(addEty)) {
                        addEty = new SParadata();
                    }
                    if (CollectionUtil.isNotEmpty(sParadataList)) {
                        //新增，paradata的时间
                        if (StrUtil.isEmpty(addEty.getSatelliteDesc())) {
                            addEty.setSatelliteDesc(satDesc);
                            addEty.setStmItime(sParadataList.get(0).getStmItime());
                        }
                        for (SParadata paradata : sParadataList) {
                            addEty.getParaDataGroup().put(paradata.getStmCode(), paradata);
                        }
                    }
                    allParaDataList.add(addEty);
                });
            }
        });
        CollectionUtil.sort(allParaDataList, Comparator.comparing(SParadata::getStmItime));
        vo.setParaList(allParaDataList);
        vo.setColumnList(columnList);
        return CommonResponse.success(vo);
    }

    private List<Integer> getIndex(Integer length,Integer start){
        List<Integer> retList = new ArrayList<>();
        for (int index = 1; index <= length; index++) {
            retList.add(start+index);
        }
        return retList;
    }

    /**
     * @param procDesc 处理描述
     * @param value 值
     * @return 返回  procDesc 和 ruleDesc 规则相对应的参数名描述
     * eg: parseProcDesc("0-电机关|1-电机开", "0")
     * 返回B4：电机开关状态(电机关)
     */
    public static String parseProcDesc(String procDesc, String value) {
        if (StrUtil.isNotEmpty(procDesc)) {
            //取第一个字符串
            for (String desc : procDesc.split("\\|")) {
                String checkDesc = desc.split("-")[0];
                if (checkDesc.equals(value)) {
                    return desc;
                }
            }
        }
        return value;
    }

}
