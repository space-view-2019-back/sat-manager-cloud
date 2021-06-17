package com.ht.cloud.service.impl;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.ht.cloud.entity.MSBPkg;
import com.ht.cloud.dao.mapper.MSBPkgMapper;
import com.ht.cloud.service.IMSBPkgService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-06-16
 */
@Service
@DS("sqlserver")
public class MSBPkgServiceImpl extends ServiceImpl<MSBPkgMapper, MSBPkg> implements IMSBPkgService {

}
