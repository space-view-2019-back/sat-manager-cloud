package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.BInstruction;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author LJH
 * @since 2021-04-26
 */
public interface IBInstructionService extends IService<BInstruction> {
    
    String generateInstruction(Long satelliteId, String content, Integer insType);

}
