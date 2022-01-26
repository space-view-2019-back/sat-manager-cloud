package com.ht.cloud.service;

import com.ht.cloud.entity.BFileHistory;
import com.baomidou.mybatisplus.extension.service.IService;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2021-08-05
 */
public interface IBFileHistoryService extends IService<BFileHistory> {

    /**
     * 处理已经下载的文件
     */
    void handleFtpFile();
    
    /**
     * 扫描FTP待下载文件
     */
   void scanFtpFile();
}
