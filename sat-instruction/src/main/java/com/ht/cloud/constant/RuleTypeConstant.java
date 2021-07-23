package com.ht.cloud.constant;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class RuleTypeConstant {
    public static final int THRESHOLD = 1;              //超出阈值
    public static final int DESC_NORMAL = 2;            //状态正常
    public static final int DESC_ERROR = 3;             //状态异常
    public static final int NO_CHANGE_OVER_TIME = 4;    //随时间无变化
    public static final int DECREASE_WITH_TIME = 5;     //随时间递减
    public static final int INCREASE_WITH_TIME = 6;     //随时间递增
    public static final int MODULAR_ADDITION = 8;       //模加
    public static final int EXPRESSION_CALC = 9;        //表达式计算
}