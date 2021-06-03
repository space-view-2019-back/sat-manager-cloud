package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.bo.SCaretakerLogBO;
import com.ht.cloud.entity.SCaretakerLog;
import com.ht.cloud.entity.SServiceLog;
import com.ht.cloud.vo.QueryServiceLogVo;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
public interface ISCaretakerLogService extends IService<SCaretakerLog> {

    List<SCaretakerLogBO> queryCareTakerLog(Page<SCaretakerLogBO> page, QueryServiceLogVo query);
}
