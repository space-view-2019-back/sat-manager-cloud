package com.ht.cloud.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.SDingTalkLog;
import com.ht.cloud.vo.QueryServiceLogVo;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author lijinghua
 * @since 2021-05-25
 */
public interface ISDingTalkLogService extends IService<SDingTalkLog> {

    IPage<SDingTalkLog> queryDingTalkLog(Page<SDingTalkLog>page, QueryServiceLogVo query);
}
