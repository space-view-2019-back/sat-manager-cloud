package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.BParamMapper;
import com.ht.cloud.model.bo.CommonResponse;
import com.ht.cloud.model.dto.param.ParamJoinParamDTO;
import com.ht.cloud.model.entity.BParam;
import com.ht.cloud.model.vo.param.ParamJoinParamVO;
import com.ht.cloud.service.IBParamService;
import com.ht.cloud.service.IRedisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-09
 */
@Service
public class BParamServiceImpl extends ServiceImpl<BParamMapper, BParam> implements IBParamService {

    @Autowired
    private BParamMapper paramMapper;

    @Autowired
    private IRedisService redisService;

    @Override
    public IPage<BParam> queryBySatellites(Page<BParam> page, List<Long> satelliteIds) {
        return paramMapper.queryBySatellites(page, satelliteIds);
    }

    @Override
    public CommonResponse<ParamJoinParamVO> joinParam(ParamJoinParamDTO query) {
        ParamJoinParamVO vo = new ParamJoinParamVO();
        return CommonResponse.success(vo);
    }

}
