package com.ht.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BFileHistory;
import com.ht.cloud.enums.FileTypeEnum;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author wh
 * @since 2021-07-16
 */
public interface IBFileHistoryService extends IService<BFileHistory> {
    
    /**
     * 扫描FTP待下载文件
     */
   void scanFtpFile();


   /**
    * 处理已经下载的文件
    */
   void handleFtpFile();

   /**
    * 处理数传文件
    * @param fileHistory
    */
   void handleDataTransDownload(BFileHistory fileHistory);
}
