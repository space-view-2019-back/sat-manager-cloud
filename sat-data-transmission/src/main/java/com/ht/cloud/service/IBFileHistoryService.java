package com.ht.cloud.service;

import com.ht.cloud.entity.BFileHistory;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2022-09-01
 */
public interface IBFileHistoryService extends IService<BFileHistory> {

    void scanFtpFile();

    void clearFtpFileLock();
}
