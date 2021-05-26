package com.ht.cloud.dao.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ht.cloud.bo.SCaretakerLogBO;
import com.ht.cloud.entity.SCaretakerLog;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
public interface SCaretakerLogMapper extends BaseMapper<SCaretakerLog> {

    List<SCaretakerLogBO> queryCareTakerLog(Long satelliteId,LocalDateTime startTime,LocalDateTime endTime);
}
