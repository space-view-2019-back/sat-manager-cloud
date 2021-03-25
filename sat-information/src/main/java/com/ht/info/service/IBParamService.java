package com.ht.info.service;

import java.util.List;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BParam;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2020-06-18
 */
public interface IBParamService extends IService<BParam> {
    List<BParam> listParamByCondition(BParam param);

    // IPage<BParam> listParamsWithJudgePaging(BParam);
}
