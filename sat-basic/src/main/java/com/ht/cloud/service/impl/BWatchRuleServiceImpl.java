package com.ht.cloud.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.type.TypeReference;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.dao.mapper.BWatchRuleMapper;
import com.ht.cloud.dto.rule.QueryJudeRuleDTO;
import com.ht.cloud.dto.rule.SaveJudeRuleConfigDTO;
import com.ht.cloud.entity.*;
import com.ht.cloud.enums.*;
import com.ht.cloud.service.*;
import com.ht.cloud.service.feign.SatHealthMonitorFeignService;
import com.ht.cloud.utils.ArrayUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.vo.QueryWatchVo;
import com.ht.cloud.vo.rule.ErrorInsVo;
import com.ht.cloud.vo.rule.RuleCaclExpVo;
import com.ht.cloud.vo.rule.RuleParamVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-08-11
 */
@Service
public class BWatchRuleServiceImpl extends ServiceImpl<BWatchRuleMapper, BWatchRule> implements IBWatchRuleService {

    @Autowired
    private BWatchRuleMapper watchRuleMapper;
    @Autowired
    private IWatchRuleTransService watchRuleTransService;
    @Autowired
    private ISUserService userService;
    @Autowired
    private IBErrorService errorService;
    @Autowired
    private IBErrorInstructionService errorInstructionService;
    @Autowired
    private SatHealthMonitorFeignService satHealthMonitorFeignService;
    @Autowired
    private IRedisService redisService;

    private WatchTargetEnum getTarget(Integer type) {
        return WatchTargetEnum.getEnum(type / 10);
    }

    @Override
    @Transactional
    public CommonResponse<?> saveOrUpdateList(List<SaveJudeRuleConfigDTO> saveList, Long insertUserId) {
        List<BWatchRule> watchRuleList = new ArrayList<>();
        List<BErrorInstruction> errorInstructionList = new ArrayList<>();
        Boolean isParam = false;
        BError bError = null;
        for (SaveJudeRuleConfigDTO item : saveList) {
            BWatchRule ety = new BWatchRule();
            BeanUtil.copyProperties(item, ety);
            ety.setFailHandleConfig(JacksonUtil.toJsonString(item.getFailHandleConfig()));
            ety.setSuccessHandleConfig(JacksonUtil.toJsonString(item.getSuccessHandleConfig()));
            ety.setType(WatchTypeEnum.getEnum(item.getType()));
            ety.setFormula(transToExp(item.getFormulaInfo(), true));
            ety.setTarget(getTarget(ety.getType().getType()));
            ety.setUpdateTime(LocalDateTime.now());
            ety.setUpdateUserId(insertUserId);
            if (WatchTargetEnum.DIRECT_INS_COM.equals(ety.getTarget())
                    || WatchTargetEnum.INDIRECT_INS_COM.equals(ety.getTarget())
                    || WatchTargetEnum.PROGRAM_DATA_BLOCK_COM.equals(ety.getTarget())
                    || WatchTargetEnum.PROGRAM_INS_BLOCK_COM.equals(ety.getTarget())
                    || WatchTargetEnum.DIRECT_INS_PRI.equals(ety.getTarget())
            ) {
                int checkCount = lambdaQuery().eq(BWatchRule::getSatelliteId, item.getSatelliteId()).eq(BWatchRule::getType, ety.getType()).ne(ObjectUtil.isNotNull(item.getId()),BWatchRule::getId, item.getId()).count();
                if (checkCount > 0) {
                    return CommonResponse.error(ety.getTarget().getDesc()+" 配置已存在，请勿重复添加");
                }
            }
            //指令判断规则，需要特殊处理
            if (WatchTypeEnum.ERROR_RULE.getType().equals(item.getType())) {
                if (ObjectUtil.isEmpty(item.getErrorInfo())) {
                    return CommonResponse.error("缺少故障信息");
                }
                bError = new BError();
                BeanUtil.copyProperties(item.getErrorInfo(), bError);
                if (StrUtil.hasBlank(bError.getCode(),bError.getName()
                    ,bError.getMainSystem(),bError.getRelatedSystem())) {
                    return CommonResponse.error("故障信息不完整");
                }
                if (ObjectUtil.isEmpty(bError.getPriority())
                    || bError.getPriority() > 9|| bError.getPriority() < 0 ) {
                    return CommonResponse.error("优先级别为1~9");
                }
                bError.setInsertTime(LocalDateTime.now());
                bError.setSatelliteId(item.getSatelliteId());
                if (ObjectUtil.isNotEmpty(bError.getId())) {
                    BError dbError = errorService.lambdaQuery().select(BError::getInsertTime, BError::getLastOccurrenceTime).eq(BError::getId, bError.getId()).one();
                    bError.setInsertTime(dbError.getInsertTime());
                    bError.setLastOccurrenceTime(dbError.getLastOccurrenceTime());
                }
                errorService.saveOrUpdate(bError);
                // ErrorIns 和 watchrule 直接全部移除
                List<Long> removeErrorInsList = errorInstructionService.lambdaQuery().select(BErrorInstruction::getId).eq(BErrorInstruction::getErrorId, bError.getId()).list().stream().map(removeItem -> removeItem.getId()).collect(Collectors.toList());
                if (CollectionUtil.isNotEmpty(removeErrorInsList)) {
                    errorInstructionService.lambdaUpdate().in(BErrorInstruction::getId, removeErrorInsList).remove();
                    removeErrorInsList.add(bError.getId());
                    lambdaUpdate().in(BWatchRule::getTypeId, removeErrorInsList).remove();
                }
                analysisErrorIns(item, ety.getSuccessHandleConfig(), errorInstructionList, watchRuleList);
                ety.setSuccessHandleConfig(item.getSuccessHandleConfig().toString());
                ety.setTypeId(bError.getId());
                ety.setRuleDesc(WatchTargetEnum.ERROR_RULE.getDesc() + "_" + bError.getName());
                watchRuleList.forEach(rule -> {
                    rule.setTarget(getTarget(rule.getType().getType()));
                });
            }
            if (WatchTypeEnum.DIRECT_INS_PRI_BEFORE.getType().equals(item.getType())
                    || WatchTypeEnum.DIRECT_INS_PRI_AFTER.getType().equals(item.getType())) {
                Object valObj = redisService.hGet(RedisGlobalConstant.HASH_SMC_INSTRUCTION_INSTRUCTIONID_BINSTRUCTION, item.getTypeId().toString());
                if (ObjectUtil.isNotEmpty(valObj)) {
                    ety.setRuleDesc(WatchTargetEnum.DIRECT_INS_PRI.getDesc() + "_" + JacksonUtil.parseObject(valObj.toString(), BInstruction.class).getName());
                }
            }
            if(WatchTypeEnum.TELEMETRY_PARAM.getType().equals(item.getType())
                || WatchTypeEnum.CUSTOM_PARAM.getType().equals(item.getType())){
                ety.setParamId(Long.valueOf(RegexUtil.getSnowflakeIds(ety.getFormula()).get(0)));
                isParam = true;
            }
            watchRuleList.add(ety);
        }
        saveOrUpdateBatch(watchRuleList);
        if (CollectionUtil.isNotEmpty(errorInstructionList)) {
            for (BErrorInstruction item : errorInstructionList) {
                item.setErrorId(bError.getId());
            }
            errorInstructionService.saveOrUpdateBatch(errorInstructionList);
        }
        if(isParam){
            satHealthMonitorFeignService.refreshTelemetryRule();
        }
        return CommonResponse.success();
    }

    @Override
    public List<QueryWatchVo> queryList(QueryJudeRuleDTO dto) {
        Map<Long,String> userMap = new HashMap<>();
        List<BWatchRule> queryList = watchRuleMapper.queryList(dto);
        queryList.forEach(item -> {
            item.setFormula(idTrans(item.getFormula()));
        });
        Set<Long> userIdSet =  queryList.stream().filter(item->ObjectUtil.isNotEmpty(item.getUpdateUserId())).map(item->item.getUpdateUserId()).collect(Collectors.toSet());
        if(CollectionUtil.isNotEmpty(userIdSet)){
            userMap.putAll(userService.lambdaQuery().in(SUser::getId,userIdSet).list().stream().collect(Collectors.toMap(e->e.getId(),e->e.getNickname())));
        }
        Set<Long> queryErrorId = queryList.stream().filter(item -> WatchTargetEnum.ERROR_RULE.equals(item.getTarget()))
                .map(item -> item.getTypeId()).collect(Collectors.toSet());
        Map<Long, BError> queryErrorMap = new HashMap<>();
        if (CollectionUtil.isNotEmpty(queryErrorId)) {
            queryErrorMap.putAll(errorService.lambdaQuery().in(BError::getId, queryErrorId).list().stream().collect(Collectors.toMap(BError::getId, e -> e)));
        }
        Map<String, List<BWatchRule>> groupMap = queryList.stream().collect(Collectors.groupingBy(e -> getGroupKey(e)));
        List<QueryWatchVo> retList = new ArrayList<>();
        groupMap.keySet().stream().forEach(key -> {
            BWatchRule  firstRule = groupMap.get(key).get(0);
            QueryWatchVo addVo =   QueryWatchVo.builder()
                    .updateTime(firstRule.getUpdateTime())
                    .updateUser(userMap.getOrDefault(firstRule.getUpdateUserId(),"无"))
                    .build();
            retList.add(addVo);
            String[] itemInfo = key.split("_");
            WatchTargetEnum watchTargetEnum = WatchTargetEnum.getEnum(Integer.valueOf(itemInfo[0]));
            if (watchTargetEnum.equals(WatchTargetEnum.TELEMETRY_PARAM)
                    || watchTargetEnum.equals(WatchTargetEnum.CUSTOM_PARAM)) {
                groupMap.get(key).forEach((curInfo) -> {
                    Map<Integer, BWatchRule> map = new HashMap<>();
                    map.put(curInfo.getType().getType(), curInfo);
                    addVo.setTarget(curInfo.getTarget());
                    addVo.setDesc(curInfo.getRuleDesc());
                    addVo.setWatchMap(map);
                });
            } else{
                if (WatchTargetEnum.ERROR_RULE.equals(watchTargetEnum)){
                    Long checkId = Long.valueOf(itemInfo[1]);
                    addVo.setErrorInfo(queryErrorMap.get(checkId));
                }
                addVo.setTarget(watchTargetEnum);
                addVo.setDesc(groupMap.get(key).get(0).getRuleDesc());
                addVo.setWatchMap(groupMap.get(key).stream().collect(Collectors.toMap(e -> e.getType().getType(), e -> e)));
            }
        });
        return retList;
    }

    private String getGroupKey(BWatchRule watchRule){
        String groupKey = watchRule.getTarget().getType() +"_",dtlKey = String.valueOf(watchRule.getTypeId());
        if(ObjectUtil.isEmpty(watchRule.getTypeId())){
            dtlKey = WatchTargetEnum.TELEMETRY_PARAM.equals(watchRule.getTarget()) ?  String.valueOf(watchRule.getId()): String.valueOf(watchRule.getTarget().getType());
        }
       return groupKey + dtlKey;
    }

    @Override
    public CommonResponse<?> removeEty(List<Long> removeIds) {
        List<BWatchRule> watchRuleList = lambdaQuery().in(BWatchRule::getId, removeIds).list();
        if (CollectionUtil.isEmpty(watchRuleList)) {
            return CommonResponse.success();
        }
        AtomicBoolean isErrorIns = new AtomicBoolean(false);
        watchRuleList.forEach(item -> {
            if (WatchTargetEnum.ERROR_RULE.equals(item.getTarget())) {
                isErrorIns.set(true);
                return;
            }
        });
        if (isErrorIns.get()) {
            //需要递归移除
            List<Long> removeErrorInsList = errorInstructionService.lambdaQuery().select(BErrorInstruction::getId).eq(BErrorInstruction::getErrorId, removeIds.get(0)).list().stream().map(removeItem -> removeItem.getId()).collect(Collectors.toList());
            if (CollectionUtil.isNotEmpty(removeErrorInsList)) {
                errorInstructionService.lambdaUpdate().in(BErrorInstruction::getId, removeErrorInsList).remove();
                lambdaUpdate().in(BWatchRule::getTypeId, removeErrorInsList).remove();
            }
        }
        lambdaUpdate().in(BWatchRule::getId, removeIds).remove();
        return CommonResponse.success();
    }

    private RuleCaclExpVo getEmptyExpVo(){
        RuleCaclExpVo empty =  RuleCaclExpVo.builder().fakeId(IdUtil.getSnowflake(0, 0).nextId()).isLast(true).type("branch").build();
        RuleCaclExpVo dtl =  RuleCaclExpVo.builder().form(RuleParamVo.builder().build()).fakeId(IdUtil.getSnowflake(0, 0).nextId()).isLast(true).type("condition").build();
        empty.getChildren().add(dtl);
        return empty;
    }

    @Override
    public CommonResponse<?> showErrorInfo(Long errorId) {
        List<BErrorInstruction> errorInstructionList = errorInstructionService.lambdaQuery().eq(BErrorInstruction::getErrorId, errorId).orderByAsc(BErrorInstruction::getSort).list();
        if (CollectionUtil.isEmpty(errorInstructionList)) {
            return CommonResponse.success();
        }
        List<Long> errorInsId = errorInstructionList.stream().map(item -> item.getId()).collect(Collectors.toList());
        String watchRuleKeyFmt = "%s_%s";
        Map<String, BWatchRule> watchRuleMap = lambdaQuery().in(BWatchRule::getTypeId, errorInsId).list().stream().collect(Collectors.toMap(e -> String.format(watchRuleKeyFmt, e.getType(), e.getTypeId()), e -> e));
        List<BErrorInstruction> mainList = errorInstructionList.stream().filter(item -> ObjectUtil.isEmpty(item.getParentId())).collect(Collectors.toList());
        Map<Long, List<BErrorInstruction>> errorInsGroupMap = errorInstructionList.stream().filter(item -> ObjectUtil.isNotEmpty(item.getParentId())).collect(Collectors.groupingBy(BErrorInstruction::getParentId));
        List<ErrorInsVo> ret = new ArrayList<>();
        mainList.forEach(errorInstruction -> {
            BWatchRule priBeforeWatch = watchRuleMap.get(String.format(watchRuleKeyFmt, WatchTypeEnum.ERROR_INS_PRI_BEFORE, errorInstruction.getId()));
            BWatchRule priAfterWatch = watchRuleMap.get(String.format(watchRuleKeyFmt, WatchTypeEnum.ERROR_INS_PRI_AFTER, errorInstruction.getId()));
            ErrorInsVo instructionVo = ErrorInsVo.builder()
                    .type(RuleNoteTypeEnum.INSTRUCTION)
                    .sort(errorInstruction.getSort())
                    .fakeId(IdUtil.getSnowflake(0, 0).nextId())
                    .instructionId(errorInstruction.getInstructionId())
                    .errorId(errorInstruction.getErrorId())
                    .postFormula(ObjectUtil.isNotEmpty(priAfterWatch)?idTrans(priAfterWatch.getFormula()):StrUtil.EMPTY)
                    .postFormulaInfo(ObjectUtil.isNotEmpty(priAfterWatch)?analysisExp(priAfterWatch.getFormula(),null):getEmptyExpVo())
                    .preFormula(ObjectUtil.isNotEmpty(priBeforeWatch)?idTrans(priBeforeWatch.getFormula()):StrUtil.EMPTY)
                    .preFormulaInfo(ObjectUtil.isNotEmpty(priBeforeWatch)?analysisExp(priBeforeWatch.getFormula(),null):getEmptyExpVo())
                    .build();
            ret.add(instructionVo);
            List<BErrorInstruction> subList = errorInsGroupMap.get(errorInstruction.getId());
            if (CollectionUtil.isNotEmpty(subList)) {
                subList.sort(Comparator.comparing(BErrorInstruction::getSort));
                ErrorInsVo branchVo = ErrorInsVo.builder()
                        .type(RuleNoteTypeEnum.BRANCH)
                        .fakeId(IdUtil.getSnowflake(0, 0).nextId())
                        .sort(errorInstruction.getSort())
                        .build();
                ret.add(branchVo);
                subList.forEach(subErrorIns -> {
                    BWatchRule groupPriBeforeWatch = watchRuleMap.get(String.format(watchRuleKeyFmt, WatchTypeEnum.ERROR_INS_GROUP_PRI_BEFORE, subErrorIns.getId()));
                    if(ObjectUtil.isNull(groupPriBeforeWatch)){
                        return;
                    }
                    ErrorInsVo groupVo = ErrorInsVo.builder()
                            .type(RuleNoteTypeEnum.GROUP)
                            .fakeId(IdUtil.getSnowflake(0, 0).nextId())
                            .parentId(branchVo.getFakeId())
                            .sort(subErrorIns.getSort())
                            .preFormula(idTrans(groupPriBeforeWatch.getFormula()))
                            .preFormulaInfo(analysisExp(groupPriBeforeWatch.getFormula(),null))
                            .build();
                    branchVo.getChildren().add(groupVo);
                    List<BErrorInstruction> subDtlList = errorInsGroupMap.get(subErrorIns.getId());
                    if (CollectionUtil.isNotEmpty(subDtlList)) {
                        subDtlList.sort(Comparator.comparing(BErrorInstruction::getSort));
                        subDtlList.forEach(subDtl -> {
                            BWatchRule subPriBeforeWatch = watchRuleMap.get(String.format(watchRuleKeyFmt, WatchTypeEnum.ERROR_INS_GROUP_PRI_BEFORE, subDtl.getId()));
                            BWatchRule subPriAfterWatch = watchRuleMap.get(String.format(watchRuleKeyFmt, WatchTypeEnum.ERROR_INS_GROUP_PRI_AFTER, subDtl.getId()));
                            groupVo.getChildren().add(ErrorInsVo.builder()
                                    .type(RuleNoteTypeEnum.INSTRUCTION)
                                    .sort(subDtl.getSort())
                                    .fakeId(IdUtil.getSnowflake(0, 0).nextId())
                                    .instructionId(subDtl.getInstructionId())
                                    .errorId(subDtl.getErrorId())
                                    .parentId(groupVo.getFakeId())
                                    .postFormula(ObjectUtil.isNotEmpty(subPriAfterWatch)?idTrans(subPriAfterWatch.getFormula()):StrUtil.EMPTY)
                                    .postFormulaInfo(ObjectUtil.isNotEmpty(subPriAfterWatch)?analysisExp(subPriAfterWatch.getFormula(),null):getEmptyExpVo())
                                    .preFormula(ObjectUtil.isNotEmpty(subPriBeforeWatch)?idTrans(subPriBeforeWatch.getFormula()):StrUtil.EMPTY)
                                    .preFormulaInfo(ObjectUtil.isNotEmpty(subPriBeforeWatch)?analysisExp(subPriBeforeWatch.getFormula(),null):getEmptyExpVo())
                                    .build());
                        });
                    }
                });
            }
        });
        return CommonResponse.success(ret);
    }


    private String idTrans(String exp) {
        Map<String, BParam> transMap = new HashMap<>();
        RegexUtil.getSnowflakeIds(exp).stream().collect(Collectors.toSet()).forEach(item -> {
            String redisKey = RedisGlobalConstant.HASH_SMC_INSTRUCTION_PARAM;
            Object redisVal = redisService.hGet(redisKey, item);
            if (ObjectUtil.isNotEmpty(redisVal)) {
                BParam param = JacksonUtil.parseObject(redisVal.toString(), BParam.class);
                transMap.put(item, param);
            }
        });
        for (String key : transMap.keySet()) {
            exp = exp.replaceAll(key, transMap.get(key).getParaCode());
        }
        return exp;
    }


    private void analysisErrorIns(SaveJudeRuleConfigDTO ruleDto, String config, List<BErrorInstruction> errorInstructions, List<BWatchRule> watchRules) {
        if (StrUtil.isNotBlank(config)) {
            JSONArray confgJson = JSONArray.parseArray(config);
            for (int index = 0; index < confgJson.size(); index++) {
                JSONObject configObj = confgJson.getJSONObject(index);
                if (configObj.getBoolean("selected")) {
                    if ("自动处置".equals(configObj.getString("title"))) {
                        JSONObject autoConfig = configObj.getJSONArray("children").getJSONObject(0);
                        String configInfo = autoConfig.getString("config");
                        List<ErrorInsVo> errorInsVos = JacksonUtil.parseObject(configInfo, new TypeReference<List<ErrorInsVo>>() {
                        });
                        List<BErrorInstruction> analysisList = analysisErrorInsJson(errorInsVos, null, ruleDto.getTypeId(), ruleDto.getSatelliteId(), false);
                        analysisList.forEach(item -> {
                            if (CollectionUtil.isNotEmpty(item.getWatchRuleList())) {
                                watchRules.addAll(item.getWatchRuleList());
                            }
                        });
                        errorInstructions.addAll(analysisList);
                        autoConfig.getJSONArray("config").clear();
                    }
                }
            }
            ruleDto.setSuccessHandleConfig(JacksonUtil.toJsonString(confgJson));
        }
    }

    private List<BErrorInstruction> analysisErrorInsJson(List<ErrorInsVo> errorInsVos, Long parentId, Long errorId, Long satelliteId,boolean isGroup) {
        List<BErrorInstruction> ret = new ArrayList<>();
        AtomicInteger sort = new AtomicInteger(1);
        Long nexParentId = parentId;
        for(ErrorInsVo errorInsVo:errorInsVos){
            RuleNoteTypeEnum nodeType = errorInsVo.getType();
            BErrorInstruction addEty = BErrorInstruction.builder()
                    .errorId(errorId)
                    .parentId(parentId)
                    .id(IdUtil.getSnowflake(0, 0).nextId())
                    .sort(sort.getAndIncrement()).build();
            boolean formGroup = false,fromIns =false,isAdd = true;
            switch (nodeType) {
                case INSTRUCTION:
                    addEty.setType(isGroup ? ErrorInsTypeEnum.GROUP:ErrorInsTypeEnum.ERROR_INS);
                    addEty.setInstructionId(errorInsVo.getInstructionId());
                    if (ObjectUtil.isNotEmpty(errorInsVo.getPostFormulaInfo())) {
                        addWatchEty(satelliteId, addEty, isGroup ? WatchTypeEnum.ERROR_INS_GROUP_PRI_AFTER : WatchTypeEnum.ERROR_INS_PRI_AFTER, transToExp(errorInsVo.getPostFormulaInfo(), true));
                    }
                    if (ObjectUtil.isNotEmpty(errorInsVo.getPreFormulaInfo())) {
                        addWatchEty(satelliteId, addEty, isGroup ? WatchTypeEnum.ERROR_INS_GROUP_PRI_BEFORE : WatchTypeEnum.ERROR_INS_PRI_BEFORE, transToExp(errorInsVo.getPreFormulaInfo(), true));
                    }
                    nexParentId = addEty.getId();
                    break;
                case BRANCH:
                    isAdd = false;
                    break;
                case GROUP:
                    formGroup = true;
                    addEty.setType(ErrorInsTypeEnum.BRANCH);
                    nexParentId = addEty.getId();
                    addWatchEty(satelliteId, addEty, WatchTypeEnum.ERROR_INS_GROUP_PRI_BEFORE, transToExp(errorInsVo.getPreFormulaInfo(), true));
                    break;
                default:
                    /*其他什么都不做*/
                    break;
            }
            if(isAdd){
                ret.add(addEty);
            }
            if (CollectionUtil.isNotEmpty(errorInsVo.getChildren())) {
                ret.addAll(analysisErrorInsJson(errorInsVo.getChildren(),nexParentId, errorId, satelliteId, formGroup));
            }
        }
        return ret;
    }

    private void addWatchEty(Long satelliteId, BErrorInstruction errorIns, WatchTypeEnum watchTypeEnum, String formula) {
        if(StrUtil.isEmpty(formula)){
            throw new RuntimeException("表达式传参错误");
        }
        errorIns.getWatchRuleList().add(
                BWatchRule.builder()
                        .type(watchTypeEnum)
                        .typeId(errorIns.getId())
                        .formula(formula)
                        .satelliteId(satelliteId)
                        .status(true).build()
        );
    }

   private RuleCaclExpVo analysisExp(String exp,Long satelliteId){
       return watchRuleTransService.analysisExp(exp,satelliteId);
   }

    private  String transToExp(RuleCaclExpVo expVo){
        return watchRuleTransService.transToExp(expVo);
    }

    private String transToExp(RuleCaclExpVo expVo, boolean isSave){
        return watchRuleTransService.transToExp(expVo,isSave);
    }

}