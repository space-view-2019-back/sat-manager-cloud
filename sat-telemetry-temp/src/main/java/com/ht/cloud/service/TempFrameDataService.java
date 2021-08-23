package com.ht.cloud.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ht.cloud.entity.BFrameData;

/**
 * <p>
 * 服务类
 * </p>
 *
 * @author JiachengLai
 * @since 2021-03-23
 */
@DS("postgresql")
public interface TempFrameDataService extends IService<BFrameData> {
    
   void queryPgDataInsertToTD(int count);
    
}
