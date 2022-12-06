package com.ht.cloud.service.impl;

import cn.hutool.core.collection.CollectionUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import com.ht.cloud.constant.RedisGlobalConstant;
import com.ht.cloud.entity.BParam;
import com.ht.cloud.enums.ParamJudgeTypeEnum;
import com.ht.cloud.enums.RuleCalcEnum;
import com.ht.cloud.enums.RuleNoteTypeEnum;
import com.ht.cloud.service.IRedisService;
import com.ht.cloud.service.IWatchRuleTransService;
import com.ht.cloud.utils.ArrayUtil;
import com.ht.cloud.utils.JacksonUtil;
import com.ht.cloud.utils.RegexUtil;
import com.ht.cloud.utils.StrUtil;
import com.ht.cloud.vo.rule.RuleCaclExpVo;
import com.ht.cloud.vo.rule.RuleParamVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class WatchRuleTransServiceImpl implements IWatchRuleTransService {

    private char LEFT_PAR = '(', RIGHT_PAR = ')';

    @Autowired
    private IRedisService redisService;

    public void  translateExp(StringBuffer sb, String exp){
        if (LEFT_PAR == exp.charAt(0)) {
            int leftCount = 0, rightCount = 0, charCount = 0, startIndex = 1;
            boolean hasLogic = false;
            for (char chars : exp.toCharArray()) {
                if (LEFT_PAR == chars) {
                    leftCount++;
                }
                if (RIGHT_PAR == chars) {
                    rightCount++;
                }
                charCount++;
                if (leftCount == rightCount && leftCount != 0) {
                    if (exp.length() == charCount && !hasLogic) {
                        translateExp(sb, exp.substring(1, charCount - 1));
                        break;
                    }
                    int endIndex = charCount - 1;
                    RuleCalcEnum logic = null;
                    if (charCount + 2 < exp.length()) {
                        logic = RuleCalcEnum.getEnum(exp.substring(charCount, charCount + 2));
                        hasLogic = true;
                    } else if (hasLogic) {
                        endIndex = charCount;
                    }
                    translateExp(sb, exp.substring(startIndex, endIndex));
                    sb.append(ObjectUtil.isNotEmpty(logic)?logic.getDesc(): StrUtil.EMPTY);
                    startIndex = charCount + 2;
                    leftCount = 0;
                    rightCount = 0;
                }
            }
        } else {
            sb.append(LEFT_PAR).append(transRuleDetail(exp)).append(RIGHT_PAR);
        }
    }

    @Override
    public String  translateExp(String exp) {
        StringBuffer sb = new StringBuffer();
        translateExp(sb,exp);
        return sb.toString();
    }

    private static String TIME_DESC_FMT="，持续判断[%s]次";

    @Override
    public String transRuleDetail(String exp) {
        StringBuilder sb = new StringBuilder();
        List<Integer> posList = RegexUtil.getPosList("[&|]{2}", exp);
        int lastPost = 0, posSize = posList.size() + 1;
        for (int index = 0; index < posSize; index++) {
            Integer pos = 0, nexIndex = index + 1;
            RuleCalcEnum logic = null;
            if (nexIndex != posSize) {
                pos = posList.get(index);
                // 得到运算符
                logic = RuleCalcEnum.getEnum(exp.substring(pos, pos + 2));
            } else {
                pos = exp.length();
            }
            RuleParamVo paramVo = analysisParamExp(exp.substring(lastPost, pos),null,true);
            String[] valArray = paramVo.getValues();
            if(ParamJudgeTypeEnum.IN.equals(paramVo.getRuleType())
                    || ParamJudgeTypeEnum.NOT_IN.equals(paramVo.getRuleType())){
                valArray[0] =   StrUtil.join(",",valArray);
            }
            sb.append(paramVo.getParamCode()).append(StrUtil.EMPTY)
                    .append(String.format(paramVo.getRuleType().getMessageFormat(),valArray))
                    .append(String.format(TIME_DESC_FMT,paramVo.getResendCount()))
                    .append(ObjectUtil.isNotEmpty(logic) ? logic.getDesc() : StrUtil.EMPTY);
            lastPost = pos + 2;
        }
        return sb.toString();
    }


    @Override
    public String transToExp(RuleCaclExpVo expVo) {
        return transToExp(expVo, false);
    }

    @Override
    public String transToExp(RuleCaclExpVo expVo, boolean isSave) {
        StringBuffer buffer = new StringBuffer();
        transToExpIng(buffer, expVo, isSave);
        return buffer.toString();
    }

    /**
     * incr(1,xs001,1,2)
     *
     * @param exp
     * @return
     */
    private RuleParamVo analysisParamExp(String exp ,Long satelliteId,boolean showVal) {
        ParamJudgeTypeEnum typeEnum = ParamJudgeTypeEnum.getEnum(exp.split("\\(")[0]);
        String  paramCodeInfo = exp.split(",")[1]
                +(ObjectUtil.isEmpty(satelliteId) ? StrUtil.EMPTY: "_"+satelliteId);
        paramCodeInfo = paramCodeInfo.replace(")","");
        String[] expVals = exp.split(","), vals = new String[expVals.length - 2];
        Integer resendCount = Integer.valueOf(expVals[0].split("\\(")[1]);
        Object redisVal = redisService.hGet(RedisGlobalConstant.HASH_SMC_INSTRUCTION_PARAM,paramCodeInfo);
        BParam param = JacksonUtil.parseObject(redisVal.toString(), BParam.class);
        Map<String,String> valMap  = new HashMap<>();
        if((ParamJudgeTypeEnum.IN.equals(typeEnum)
                || ParamJudgeTypeEnum.NOT_IN.equals(typeEnum))
                && ObjectUtil.isNotEmpty(param)
                && StrUtil.isNotEmpty(param.getProcDesc())){
            String[] descArray = param.getProcDesc().split("\\|");
            for(String desc:descArray){
                String[] descInfo = desc.split("\\-");
                valMap.put(descInfo[0],descInfo[1]);
            }
        }
        for (int index = 2; index < expVals.length; index++) {
            String val = expVals[index].replace(")", "").trim();
            vals[index - 2] = val;
            if(showVal){
                vals[index - 2] = valMap.getOrDefault(val,val);
            }
        }
        return RuleParamVo.builder().resendCount(resendCount).values(vals)
                .paramCode(param.getParaCode())
                .paramId(param.getId())
                .ruleType(typeEnum)
                .build();
    }

    private void transToExpIng(StringBuffer buffer, RuleCaclExpVo expVo, boolean isSave) {
        boolean isBranch = RuleNoteTypeEnum.BRANCH.getCode().equals(expVo.getType());
        if (isBranch) {
            buffer.append(LEFT_PAR);
        }
        if (CollectionUtil.isNotEmpty(expVo.getChildren())) {
            expVo.getChildren().forEach(item -> {
                if (CollectionUtil.isNotEmpty(item.getChildren())) {
                    transToExpIng(buffer, item, isSave);
                    return;
                }
                RuleParamVo paramVo = item.getForm();
                ParamJudgeTypeEnum ruleType = paramVo.getRuleType();
                String valStr = StrUtil.EMPTY;
                if (CollectionUtil.isNotEmpty(ruleType.getComponents())) {
                    if (StrUtil.hasBlank(paramVo.getValues())) {
                        throw new RuntimeException("表达式错误");
                    }
                    //避免传入错误数据
                    valStr = "," + ArrayUtil.join(paramVo.getValues(), ",");
                }
                buffer.append(ruleType.getCode()).append("(").append(paramVo.getResendCount()).append(",")
                        .append(isSave ? paramVo.getParamId() : paramVo.getParamCode()).append(valStr).append(")");
                if (StrUtil.isNotBlank(item.getLogic())) {
                    buffer.append(RuleCalcEnum.getEnumByCode(item.getLogic()).getCalc());
                }
            });
        }
        if (isBranch) {
            buffer.append(RIGHT_PAR);
        }
        if (StrUtil.isNotBlank(expVo.getLogic())) {
            buffer.append(RuleCalcEnum.getEnumByCode(expVo.getLogic()).getCalc());
        }
    }

    @Override
    public RuleCaclExpVo analysisExp(String exp,Long satelliteId) {
        RuleCaclExpVo expVo = RuleCaclExpVo.builder()
                .fakeId(IdUtil.getSnowflake(0, 0).nextId())
                .isLast(true)
                .type(RuleNoteTypeEnum.BRANCH.getCode()).build();
        analysisExpIng(expVo,satelliteId, exp);
        return expVo;
    }

    private void analysisExpIng(RuleCaclExpVo expVo,Long satelliteId, String exp) {
        if (LEFT_PAR == exp.charAt(0)) {
            int leftCount = 0, rightCount = 0, charCount = 0, startIndex = 1;
            boolean hasLogic = false;
            for (char chars : exp.toCharArray()) {
                if (LEFT_PAR == chars) {
                    leftCount++;
                }
                if (RIGHT_PAR == chars) {
                    rightCount++;
                }
                charCount++;
                if (leftCount == rightCount && leftCount != 0) {
                    if (exp.length() == charCount && !hasLogic) {
                        analysisExpIng(expVo,satelliteId, exp.substring(1, charCount - 1));
                        break;
                    }
                    int endIndex = charCount - 1;
                    RuleCalcEnum logic = null;
                    if (charCount + 2 < exp.length()) {
                        logic = RuleCalcEnum.getEnum(exp.substring(charCount, charCount + 2));
                        hasLogic = true;
                    } else if (hasLogic) {
                        endIndex = charCount;
                    }
                    RuleCaclExpVo addExpVo = RuleCaclExpVo.builder().form(null).fakeId(IdUtil.getSnowflake(0, 0).nextId())
                            .isLast(ObjectUtil.isNotEmpty(logic) ? false : true)
                            .logic(ObjectUtil.isNotEmpty(logic) ? logic.getCode() : null).type(RuleNoteTypeEnum.BRANCH.getCode()).build();
                    analysisExpIng(addExpVo,satelliteId, exp.substring(startIndex, endIndex));
                    startIndex = charCount + 2;
                    expVo.getChildren().add(addExpVo);
                    leftCount = 0;
                    rightCount = 0;
                }
            }
        } else {
            expVo.getChildren().addAll(analysisDtlExp(exp,satelliteId));
        }
    }

    /**
     * @param exp
     * @return
     */
    private List<RuleCaclExpVo> analysisDtlExp(String exp,Long satelliteId) {
        List<RuleCaclExpVo> ret = new ArrayList<>();
        List<Integer> posList = RegexUtil.getPosList("[&|]{2}", exp);
        int lastPost = 0, posSize = posList.size() + 1;
        for (int index = 0; index < posSize; index++) {
            Integer pos = 0, nexIndex = index + 1;
            RuleCalcEnum logic = null;
            if (nexIndex != posSize) {
                pos = posList.get(index);
                // 得到运算符
                logic = RuleCalcEnum.getEnum(exp.substring(pos, pos + 2));
            } else {
                pos = exp.length();
            }
            RuleParamVo paramVo = analysisParamExp(exp.substring(lastPost, pos),satelliteId,false);
            ret.add(RuleCaclExpVo.builder().form(paramVo)
                    .fakeId(IdUtil.getSnowflake(0, 0).nextId())
                    .isLast(ObjectUtil.isNotEmpty(logic) ? false : true)
                    .logic(ObjectUtil.isNotEmpty(logic) ? logic.getCode() : null)
                    .type(RuleNoteTypeEnum.CONDITION.getCode()).build());
            lastPost = pos + 2;
        }
        return ret;
    }

}
