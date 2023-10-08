package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.model.dto.ins.OperateInsDTO;
import com.ht.cloud.model.dto.ins.QueryInsDTO;
import com.ht.cloud.model.entity.BInstruction;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * Mapper 接口
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-25
 */
public interface BInstructionMapper extends BaseMapper<BInstruction> {

    List<BInstruction> getManageList(@Param("query") QueryInsDTO query);

    List<BInstruction> getOperateInsList(@Param("query") OperateInsDTO dataDto);
}
