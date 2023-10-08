package com.ht.cloud.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.entity.BTle;
import com.ht.cloud.model.vo.QueryBtleConditionVO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-04-25
 */
public interface IBTleService extends IService<BTle> {
    BTle getLatestTleBySatelliteId(Long satelliteId);

    List<BTle> getTleByCondition(Long satelliteId, LocalDateTime time, Integer count);

    IPage<BTle> listPaging(Page<BTle> page, QueryBtleConditionVO query);
}
