package com.ht.cloud.service;

import com.ht.cloud.entity.BWatchRule;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-10-25
 */
public interface IBWatchRuleService extends IService<BWatchRule> {

   void initParamWatchRule();

}
