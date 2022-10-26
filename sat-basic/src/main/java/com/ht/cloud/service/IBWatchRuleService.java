package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.CommonResponse;
import com.ht.cloud.dto.rule.QueryJudeRuleDTO;
import com.ht.cloud.dto.rule.SaveJudeRuleConfigDTO;
import com.ht.cloud.entity.BWatchRule;
import com.ht.cloud.vo.QueryWatchVo;
import com.ht.cloud.vo.rule.RuleCaclExpVo;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-08-11
 */
public interface IBWatchRuleService extends IService<BWatchRule> {

    String translateExp(String exp);

    String transToExp(RuleCaclExpVo expVo);

    RuleCaclExpVo analysisExp(String exp,Long satelliteId);

    CommonResponse<?> saveOrUpdateList(List<SaveJudeRuleConfigDTO> saveList,Long insertUserId);

    List<QueryWatchVo> queryList(@Param("query") QueryJudeRuleDTO dto);

    CommonResponse<?> removeEty(List<Long> removeIds);

    CommonResponse<?> showErrorInfo(Long errorId);
}
