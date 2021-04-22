package com.ht.cloud.dao.mapper;

import com.ht.cloud.entity.BInstruction;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author LJH
 * @since 2021-04-15
 */
public interface BInstructionMapper extends BaseMapper<BInstruction> {

    BInstruction queryByContent(String content);
}
