package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.rule.QueryJudeRuleDTO;
import com.ht.cloud.model.dto.rule.SaveJudeRuleConfigDTO;
import com.ht.cloud.model.entity.BWatchRule;
import com.ht.cloud.model.vo.QueryWatchVo;
import com.ht.cloud.model.vo.rule.RuleCaclExpVo;
import org.apache.ibatis.annotations.Param;

import java.util.List;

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
