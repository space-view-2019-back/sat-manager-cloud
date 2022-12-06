package com.ht.cloud.service;

import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.vo.rule.RuleCaclExpVo;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;
import java.util.Set;




public interface IWatchRuleTransService {


    /**
     * 联合表达式中文转换
     * @param exp
     * @return
     */
    String translateExp(String exp);

    /**
     * 单个表达式中文转换
     * @param exp
     * @return
     */
    String transRuleDetail(String exp);


    /**
     * json 转表达式
     * @param expVo
     * @param isSave 保存会转ID，查询转Code
     * @return
     */
    String transToExp(RuleCaclExpVo expVo, boolean isSave);

    /**
     * json 转表达式
     * @param expVo
     * @return
     */
    String transToExp(RuleCaclExpVo expVo);

    /**
     * 表达式转JSON
     * @param exp
     * @param satelliteId
     * @return
     */
    RuleCaclExpVo analysisExp(String exp,Long satelliteId);

}