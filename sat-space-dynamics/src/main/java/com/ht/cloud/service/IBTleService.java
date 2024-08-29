package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.dto.QuerySateFormationDto;
import com.ht.cloud.entity.vo.SateFormationVo;
import com.ht.cloud.model.entity.BTle;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-09-02
 */
public interface IBTleService extends IService<BTle> {

    SateFormationVo sateFormation(QuerySateFormationDto sateFormationDto);
}
