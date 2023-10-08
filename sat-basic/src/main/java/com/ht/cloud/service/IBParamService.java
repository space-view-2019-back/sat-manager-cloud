package com.ht.cloud.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.param.ParamJoinParamDTO;
import com.ht.cloud.model.entity.BParam;
import com.ht.cloud.model.vo.param.ParamJoinParamVO;

import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
public interface IBParamService extends IService<BParam> {
    IPage<BParam> queryBySatellites(Page<BParam> page, List<Long> satelliteIds);

    CommonResponse<ParamJoinParamVO> joinParam(ParamJoinParamDTO query);
}
