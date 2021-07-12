package com.ht.cloud.service.impl;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ht.cloud.dao.mapper.PGBInstructionMapper;
import com.ht.cloud.entity.PGBInstruction;
import com.ht.cloud.service.IPGBInstructionService;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-07-12
 */
@Service
@DS("postgresql")
public class PGBInstructionServiceImpl extends ServiceImpl<PGBInstructionMapper, PGBInstruction> implements IPGBInstructionService {

}
