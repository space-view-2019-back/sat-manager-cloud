package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.model.dto.release.QueryReleaseLogDTO;
import com.ht.cloud.model.entity.SReleaseLog;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-08-01
 */
public interface ISReleaseLogService extends IService<SReleaseLog> {

    Page<SReleaseLog> listPage(QueryReleaseLogDTO dto);
}
