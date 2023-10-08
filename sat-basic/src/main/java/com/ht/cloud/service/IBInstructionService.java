package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.dto.ins.OperateInsDTO;
import com.ht.cloud.model.dto.ins.QueryInsDTO;
import com.ht.cloud.model.entity.BInstruction;

import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-25
 */
public interface IBInstructionService extends IService<BInstruction> {

    List<BInstruction> getManageList(QueryInsDTO query);

    List<BInstruction> getOperateInsList(OperateInsDTO dataDto);
}
