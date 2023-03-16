package com.ht.cloud.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.PGBPackageDataMapper;
import com.ht.cloud.dao.mapper.PGBParamDataMapper;
import com.ht.cloud.entity.BPackageData;
import com.ht.cloud.entity.BParamData;
import com.ht.cloud.service.IPGBPackageDataService;
import com.ht.cloud.service.IPGBParamDataService;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-01-24
 */
@Service
public class PGBPackageDataServiceImpl extends ServiceImpl<PGBPackageDataMapper, BPackageData> implements IPGBPackageDataService {

}
