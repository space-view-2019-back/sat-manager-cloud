package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.PGBFrameDataMapper;
import com.ht.cloud.dao.mapper.PGBParamDataMapper;
import com.ht.cloud.dao.mapper.PGBParamMapper;
import com.ht.cloud.entity.BFrameData;
import com.ht.cloud.entity.PGBParam;
import com.ht.cloud.service.IPGBFrameDataService;
import com.ht.cloud.service.IPGBParamService;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-06-16
 */
@Service
public class PGBFrameServiceImpl extends ServiceImpl<PGBFrameDataMapper, BFrameData> implements IPGBFrameDataService {

}
